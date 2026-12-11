package com.eventplatform;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
class EventService {
    private static final Set<String> FIELD_TYPES = Set.of(
            "SHORT_TEXT", "LONG_TEXT", "EMAIL", "PHONE", "NUMBER",
            "DROPDOWN", "RADIO", "CHECKBOX", "DATE");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE = Pattern.compile("^[+0-9() .-]{7,20}$");

    private final EventRepository events;
    private final OrganizationRepository organizations;
    private final TicketCategoryRepository tickets;
    private final RegistrationFieldRepository fields;
    private final RegistrationRepository registrations;
    private final ApplicationEventPublisher eventPublisher;

    EventService(EventRepository events, OrganizationRepository organizations,
                 TicketCategoryRepository tickets, RegistrationFieldRepository fields,
                 RegistrationRepository registrations, ApplicationEventPublisher eventPublisher) {
        this.events = events;
        this.organizations = organizations;
        this.tickets = tickets;
        this.fields = fields;
        this.registrations = registrations;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    List<ApiDtos.EventSummary> listEvents(Long organizationId) {
        return summaries(events.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId));
    }

    @Transactional(readOnly = true)
    ApiDtos.Dashboard dashboard(Long organizationId) {
        List<Event> ownedEvents = events.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId);
        List<ApiDtos.EventSummary> summaries = summaries(ownedEvents);
        long totalRegistrations = summaries.stream().mapToLong(ApiDtos.EventSummary::registrations).sum();
        long activeEvents = ownedEvents.stream().filter(event -> event.published && !event.closed && !event.cancelled).count();
        List<Registration> recentRows = registrations.findRecentByOrganization(
                organizationId, PageRequest.of(0, 5)).getContent();
        Map<Long, String> recentTickets = tickets.findAllById(
                recentRows.stream().map(row -> row.ticketCategoryId).distinct().toList()).stream()
                .collect(Collectors.toMap(ticket -> ticket.id, ticket -> ticket.name));
        List<ApiDtos.RegistrationView> recent = recentRows.stream()
                .map(row -> registrationView(row, recentTickets.getOrDefault(row.ticketCategoryId, "Ticket")))
                .toList();
        return new ApiDtos.Dashboard(ownedEvents.size(), activeEvents, totalRegistrations, summaries, recent);
    }

    @Transactional
    ApiDtos.EventDetail create(Long organizationId, ApiDtos.EventRequest request) {
        Organization organization = organizations.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Organization account not found."));
        validateRequest(request);
        Event event = new Event();
        event.organization = organization;
        event.slug = uniqueSlug(request.name());
        event.createdAt = Instant.now();
        apply(event, request);
        events.save(event);
        saveFields(event.id, request.fields());
        saveTickets(event.id, request.tickets(), List.of());
        return detail(event);
    }

    @Transactional
    ApiDtos.EventDetail update(Long organizationId, Long eventId, ApiDtos.EventRequest request) {
        Event event = ownedEvent(organizationId, eventId);
        validateRequest(request);
        apply(event, request);
        fields.deleteAllByEventId(event.id);
        saveFields(event.id, request.fields());
        saveTickets(event.id, request.tickets(), tickets.findAllByEventIdOrderById(event.id));
        return detail(event);
    }

    @Transactional
    ApiDtos.EventDetail changeState(Long organizationId, Long eventId, ApiDtos.EventStateRequest state) {
        Event event = ownedEvent(organizationId, eventId);
        event.published = state.published();
        event.closed = state.closed();
        event.cancelled = state.cancelled();
        if (event.cancelled) event.closed = true;
        return detail(event);
    }

    @Transactional
    String updateImage(Long organizationId, Long eventId, String imageUrl, boolean logo) {
        Event event = ownedEvent(organizationId, eventId);
        String oldUrl = logo ? event.logoUrl : event.bannerUrl;
        if (logo) event.logoUrl = imageUrl;
        else event.bannerUrl = imageUrl;
        return oldUrl;
    }

    @Transactional(readOnly = true)
    ApiDtos.EventDetail getEvent(Long organizationId, Long eventId) {
        return detail(ownedEvent(organizationId, eventId));
    }

    void checkOwnership(Long organizationId, Long eventId) {
        ownedEvent(organizationId, eventId);
    }

    @Transactional
    List<String> deleteEvent(Long organizationId, Long eventId) {
        Event event = ownedEvent(organizationId, eventId);
        if (registrations.countByEventId(event.id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Events with registrations cannot be deleted.");
        }
        List<String> imageUrls = List.of(
                event.bannerUrl == null ? "" : event.bannerUrl,
                event.logoUrl == null ? "" : event.logoUrl).stream().filter(url -> !url.isBlank()).toList();
        fields.deleteAllByEventId(event.id);
        tickets.deleteAllByEventId(event.id);
        events.delete(event);
        return imageUrls;
    }

    @Transactional(readOnly = true)
    ApiDtos.RegistrationExport exportRegistrations(
            Long organizationId, Long eventId, String query, Long ticketId, LocalDate from, LocalDate to) {
        Event event = ownedEvent(organizationId, eventId);
        List<ApiDtos.FieldView> eventFields = fields.findAllByEventIdOrderByPosition(event.id).stream()
                .map(field -> new ApiDtos.FieldView(field.key, field.label, field.type, field.required, field.options))
                .toList();
        return new ApiDtos.RegistrationExport(eventFields, participantRows(event, query, ticketId, from, to));
    }

    @Transactional(readOnly = true)
    ApiDtos.EventDetail publicEvent(String slug) {
        Event event = events.findPublicEvent(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This event is not available."));
        return detail(event);
    }

    @Transactional
    ApiDtos.RegistrationConfirmation register(String slug, ApiDtos.RegistrationRequest request) {
        Event event = events.findPublicEvent(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "This event is not available."));
        if (event.cancelled) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event has been cancelled.");
        }
        if (event.closed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event is not accepting registrations.");
        }
        LocalDate today = LocalDate.now();
        if ((event.registrationStart != null && today.isBefore(event.registrationStart))
                || (event.registrationEnd != null && today.isAfter(event.registrationEnd))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is not open today.");
        }

        TicketCategory ticket = tickets.lockById(request.ticketCategoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid ticket category."));
        if (!ticket.eventId.equals(event.id)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a ticket for this event.");
        }
        if (registrations.countByTicketCategoryId(ticket.id) >= ticket.capacity) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This ticket category is sold out.");
        }

        List<RegistrationField> eventFields = fields.findAllByEventIdOrderByPosition(event.id);
        Map<String, String> answers = validateAnswers(eventFields, request.answers());
        Registration registration = new Registration();
        registration.publicId = UUID.randomUUID().toString();
        registration.eventId = event.id;
        registration.ticketCategoryId = ticket.id;
        registration.registeredAt = Instant.now();
        registration.answers = answers;
        registrations.save(registration);
        String email = answers.get("email");
        if (email != null && !email.isBlank()) {
            eventPublisher.publishEvent(new RegistrationCreatedEvent(
                    email, event.name, ticket.name, registration.publicId, event.eventDate, event.venue));
        }
        return new ApiDtos.RegistrationConfirmation(registration.publicId, event.name);
    }

    @Transactional(readOnly = true)
    List<ApiDtos.RegistrationView> participantList(
            Long organizationId, Long eventId, String query, Long ticketId, LocalDate from, LocalDate to) {
        Event event = ownedEvent(organizationId, eventId);
        return participantRows(event, query, ticketId, from, to);
    }

    private List<ApiDtos.RegistrationView> participantRows(
            Event event, String query, Long ticketId, LocalDate from, LocalDate to) {
        Map<Long, String> ticketNames = tickets.findAllByEventIdOrderById(event.id).stream()
                .collect(Collectors.toMap(ticket -> ticket.id, ticket -> ticket.name));
        if (ticketId != null && !ticketNames.containsKey(ticketId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket category does not belong to this event.");
        }
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return registrations.findAllByEventIdOrderByRegisteredAtDesc(event.id).stream()
                .filter(row -> ticketId == null || row.ticketCategoryId.equals(ticketId))
                .filter(row -> from == null || !row.registeredAt.atZone(ZoneId.systemDefault()).toLocalDate().isBefore(from))
                .filter(row -> to == null || !row.registeredAt.atZone(ZoneId.systemDefault()).toLocalDate().isAfter(to))
                .filter(row -> normalizedQuery.isEmpty() || row.answers.values().stream()
                        .anyMatch(value -> value != null && value.toLowerCase(Locale.ROOT).contains(normalizedQuery)))
                .map(row -> new ApiDtos.RegistrationView(
                        row.publicId, row.registeredAt, ticketNames.get(row.ticketCategoryId), row.answers))
                .toList();
    }

    private Map<String, String> validateAnswers(List<RegistrationField> eventFields, Map<String, String> submitted) {
        Map<String, RegistrationField> definitions = eventFields.stream()
                .collect(Collectors.toMap(field -> field.key, field -> field));
        if (!definitions.keySet().containsAll(submitted.keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The form contains an unknown field.");
        }
        Map<String, String> clean = new LinkedHashMap<>();
        for (RegistrationField field : eventFields) {
            String value = submitted.getOrDefault(field.key, "").trim();
            if (field.required && value.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " is required.");
            }
            if (!value.isBlank() && field.type.equals("EMAIL") && !EMAIL.matcher(value).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid email.");
            }
            if (!value.isBlank() && field.type.equals("PHONE") && !PHONE.matcher(value).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid phone number.");
            }
            if (!value.isBlank() && field.type.equals("NUMBER")) {
                try {
                    new java.math.BigDecimal(value);
                } catch (NumberFormatException exception) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid number.");
                }
            }
            if (!value.isBlank() && field.type.equals("DATE")) {
                try {
                    LocalDate.parse(value);
                } catch (java.time.format.DateTimeParseException exception) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid date.");
                }
            }
            if (!value.isBlank() && Set.of("DROPDOWN", "RADIO").contains(field.type)
                    && (field.options == null || !field.options.contains(value))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid option for " + field.label + ".");
            }
            if (!value.isBlank() && field.type.equals("CHECKBOX")
                    && Arrays.stream(value.split(",\\s*")).anyMatch(option -> !field.options.contains(option))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose valid options for " + field.label + ".");
            }
            clean.put(field.key, value);
        }
        return clean;
    }

    private void validateRequest(ApiDtos.EventRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("Event end time must be after its start time.");
        }
        if (request.registrationStart() != null && request.registrationEnd() != null
                && request.registrationEnd().isBefore(request.registrationStart())) {
            throw new IllegalArgumentException("Registration end date must not be before its start date.");
        }
        Set<String> keys = new HashSet<>();
        for (ApiDtos.FieldInput field : request.fields()) {
            if (!FIELD_TYPES.contains(field.type())) {
                throw new IllegalArgumentException("Unsupported registration field type: " + field.type());
            }
            if (!keys.add(field.key())) {
                throw new IllegalArgumentException("Registration field keys must be unique.");
            }
            if (Set.of("DROPDOWN", "RADIO", "CHECKBOX").contains(field.type())
                    && (field.options() == null || field.options().isEmpty())) {
                throw new IllegalArgumentException(field.label() + " needs at least one option.");
            }
        }
        Map<String, ApiDtos.FieldInput> fieldsByKey = request.fields().stream()
                .collect(Collectors.toMap(ApiDtos.FieldInput::key, field -> field));
        ApiDtos.FieldInput nameField = fieldsByKey.get("full_name");
        ApiDtos.FieldInput emailField = fieldsByKey.get("email");
        if (nameField == null || !nameField.required() || emailField == null
                || !emailField.required() || !emailField.type().equals("EMAIL")) {
            throw new IllegalArgumentException("Keep required full name and email fields; email must use the email type.");
        }
        Set<String> sectionKeys = new HashSet<>();
        for (ApiDtos.SectionInput section : request.sections()) {
            if (!sectionKeys.add(section.key())) {
                throw new IllegalArgumentException("Landing page section keys must be unique.");
            }
        }
        if (request.sections().stream().noneMatch(ApiDtos.SectionInput::enabled)) {
            throw new IllegalArgumentException("At least one landing page section must be visible.");
        }
        Set<String> ticketNames = new HashSet<>();
        for (ApiDtos.TicketInput ticket : request.tickets()) {
            if (!ticketNames.add(ticket.name().trim().toLowerCase())) {
                throw new IllegalArgumentException("Ticket category names must be unique.");
            }
        }
    }

    private void apply(Event event, ApiDtos.EventRequest request) {
        event.name = request.name().trim();
        event.description = request.description().trim();
        event.category = request.category().trim();
        event.eventDate = request.eventDate();
        event.startTime = request.startTime();
        event.endTime = request.endTime();
        event.venue = request.venue().trim();
        event.online = request.online();
        event.organizerName = request.organizerName().trim();
        event.contactEmail = request.contactEmail().trim();
        event.registrationStart = request.registrationStart();
        event.registrationEnd = request.registrationEnd();
        event.pageHeading = request.pageHeading().trim();
        event.sections = request.sections();
        event.primaryColor = request.primaryColor() == null ? "#4c45c7" : request.primaryColor();
        event.accentColor = request.accentColor() == null ? "#f0ac62" : request.accentColor();
        event.fontFamily = request.fontFamily() == null ? "DM Sans" : request.fontFamily();
    }

    private void saveFields(Long eventId, List<ApiDtos.FieldInput> input) {
        for (int position = 0; position < input.size(); position++) {
            ApiDtos.FieldInput item = input.get(position);
            RegistrationField field = new RegistrationField();
            field.eventId = eventId;
            field.key = item.key();
            field.label = item.label().trim();
            field.type = item.type();
            field.required = item.required();
            field.options = item.options() == null ? List.of() : item.options();
            field.position = position;
            fields.save(field);
        }
    }

    private void saveTickets(Long eventId, List<ApiDtos.TicketInput> input, List<TicketCategory> existing) {
        Map<Long, TicketCategory> byId = existing.stream().collect(Collectors.toMap(ticket -> ticket.id, ticket -> ticket));
        Set<Long> retainedIds = new HashSet<>();
        for (ApiDtos.TicketInput item : input) {
            TicketCategory ticket;
            if (item.id() == null) {
                ticket = new TicketCategory();
                ticket.eventId = eventId;
            } else {
                if (!byId.containsKey(item.id())) {
                    throw new IllegalArgumentException("A ticket category does not belong to this event.");
                }
                ticket = tickets.lockById(item.id())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket category not found."));
                retainedIds.add(ticket.id);
            }
            long registered = ticket.id == null ? 0 : registrations.countByTicketCategoryId(ticket.id);
            if (item.capacity() < registered) {
                throw new IllegalArgumentException("Capacity cannot be lower than existing registrations.");
            }
            ticket.name = item.name().trim();
            ticket.capacity = item.capacity();
            tickets.save(ticket);
        }
        for (TicketCategory old : existing) {
            if (!retainedIds.contains(old.id)) {
                TicketCategory locked = tickets.lockById(old.id).orElse(old);
                if (registrations.existsByTicketCategoryId(locked.id)) {
                    throw new IllegalArgumentException("A ticket category with registrations cannot be removed.");
                }
                tickets.delete(locked);
            }
        }
    }

    private ApiDtos.EventDetail detail(Event event) {
        List<TicketCategory> eventTickets = tickets.findAllByEventIdOrderById(event.id);
        Map<Long, Long> counts = eventTickets.isEmpty() ? Map.of() : registrations.countByTicketIds(
                        eventTickets.stream().map(ticket -> ticket.id).toList()).stream()
                .collect(Collectors.toMap(RegistrationRepository.TicketRegistrationCount::getTicketCategoryId,
                        RegistrationRepository.TicketRegistrationCount::getRegistrations));
        List<ApiDtos.TicketView> ticketViews = eventTickets.stream().map(ticket -> {
            long registered = counts.getOrDefault(ticket.id, 0L);
            return new ApiDtos.TicketView(ticket.id, ticket.name, ticket.capacity,
                    registered, Math.max(0, ticket.capacity - registered));
        }).toList();
        List<ApiDtos.FieldView> fieldViews = fields.findAllByEventIdOrderByPosition(event.id).stream()
                .map(field -> new ApiDtos.FieldView(field.key, field.label, field.type, field.required, field.options))
                .toList();
        return new ApiDtos.EventDetail(
                event.id, event.name, event.slug, event.description, event.category, event.eventDate,
                event.startTime, event.endTime, event.venue, event.online, event.organizerName,
                event.contactEmail, event.registrationStart, event.registrationEnd, event.published, event.closed,
                event.cancelled,
                event.pageHeading, event.sections,
                event.primaryColor, event.accentColor, event.fontFamily, event.bannerUrl, event.logoUrl,
                event.organization.logoUrl, ticketViews, fieldViews);
    }

    private List<ApiDtos.EventSummary> summaries(List<Event> eventRows) {
        if (eventRows.isEmpty()) return List.of();
        List<Long> ids = eventRows.stream().map(event -> event.id).toList();
        Map<Long, Long> capacities = tickets.sumCapacityByEventIds(ids).stream()
                .collect(Collectors.toMap(TicketCategoryRepository.EventCapacity::getEventId,
                        row -> row.getCapacity() == null ? 0L : row.getCapacity()));
        Map<Long, Long> registered = registrations.countByEventIds(ids).stream()
                .collect(Collectors.toMap(RegistrationRepository.EventRegistrationCount::getEventId,
                        RegistrationRepository.EventRegistrationCount::getRegistrations));
        return eventRows.stream().map(event -> {
            long capacity = capacities.getOrDefault(event.id, 0L);
            long count = registered.getOrDefault(event.id, 0L);
            return new ApiDtos.EventSummary(event.id, event.name, event.slug, event.category, event.eventDate,
                    event.venue, event.published, event.closed, event.cancelled,
                    count, capacity, Math.max(0, capacity - count));
        }).toList();
    }

    private ApiDtos.RegistrationView registrationView(Registration registration, String ticketName) {
        return new ApiDtos.RegistrationView(registration.publicId, registration.registeredAt,
                ticketName, registration.answers);
    }

    private Event ownedEvent(Long organizationId, Long eventId) {
        return events.findByIdAndOrganizationId(eventId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
    }

    private String uniqueSlug(String name) {
        String base = name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isBlank()) base = "event";
        String slug = base;
        while (events.existsBySlug(slug)) slug = base + "-" + UUID.randomUUID().toString().substring(0, 6);
        return slug;
    }
}
