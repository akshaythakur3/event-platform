package com.eventplatform;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
class AdminService {
    private final OrganizationRepository organizations;
    private final EventRepository events;
    private final RegistrationRepository registrations;

    AdminService(OrganizationRepository organizations, EventRepository events,
                 RegistrationRepository registrations) {
        this.organizations = organizations;
        this.events = events;
        this.registrations = registrations;
    }

    @Transactional(readOnly = true)
    ApiDtos.AdminOverview overview() {
        return new ApiDtos.AdminOverview(
                organizations.count(),
                organizations.countByActiveTrue(),
                events.count(),
                registrations.countPublishedEvents(),
                registrations.count());
    }

    @Transactional(readOnly = true)
    List<ApiDtos.AdminOrganization> organizations() {
        List<Organization> rows = organizations.findAllByOrderByCreatedAtDesc();
        if (rows.isEmpty()) return List.of();
        List<Long> ids = rows.stream().map(organization -> organization.id).toList();
        var eventCounts = events.countByOrganizationIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(EventRepository.OrganizationEventCount::getOrganizationId,
                        EventRepository.OrganizationEventCount::getEvents));
        var registrationCounts = registrations.countByOrganizationIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(
                        RegistrationRepository.OrganizationRegistrationCount::getOrganizationId,
                        RegistrationRepository.OrganizationRegistrationCount::getRegistrations));
        return rows.stream()
                .map(organization -> adminOrganization(organization,
                        eventCounts.getOrDefault(organization.id, 0L),
                        registrationCounts.getOrDefault(organization.id, 0L)))
                .toList();
    }

    @Transactional
    ApiDtos.AdminOrganization setOrganizationActive(Long id, boolean active) {
        Organization organization = organizations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found."));
        organization.active = active;
        return adminOrganization(organization, events.countByOrganizationId(organization.id),
                registrations.countByOrganization(organization.id));
    }

    @Transactional(readOnly = true)
    List<ApiDtos.AdminEvent> events() {
        List<Event> rows = events.findAllByOrderByCreatedAtDesc();
        if (rows.isEmpty()) return List.of();
        List<Long> ids = rows.stream().map(event -> event.id).toList();
        var counts = registrations.countByEventIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(
                        RegistrationRepository.EventRegistrationCount::getEventId,
                        RegistrationRepository.EventRegistrationCount::getRegistrations));
        return rows.stream()
                .map(event -> adminEvent(event, counts.getOrDefault(event.id, 0L)))
                .toList();
    }

    @Transactional
    ApiDtos.AdminEvent setEventState(Long id, boolean published, boolean closed, boolean cancelled) {
        Event event = events.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        event.cancelled = cancelled;
        event.published = published && event.organization.active;
        event.closed = closed || cancelled;
        return adminEvent(event, registrations.countByEventId(event.id));
    }

    private ApiDtos.AdminOrganization adminOrganization(Organization organization, long eventCount,
                                                         long registrationCount) {
        return new ApiDtos.AdminOrganization(organization.id, organization.name, organization.email,
                organization.phone, organization.createdAt, organization.active, eventCount, registrationCount);
    }

    private ApiDtos.AdminEvent adminEvent(Event event, long registrationCount) {
        return new ApiDtos.AdminEvent(event.id, event.name, event.slug, event.organization.name,
                event.organization.email, event.eventDate, event.published, event.closed, event.cancelled,
                registrationCount);
    }
}
