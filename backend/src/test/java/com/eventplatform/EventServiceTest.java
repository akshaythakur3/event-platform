package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EventServiceTest {
    private final EventRepository events = mock(EventRepository.class);
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final TicketCategoryRepository tickets = mock(TicketCategoryRepository.class);
    private final RegistrationFieldRepository fields = mock(RegistrationFieldRepository.class);
    private final RegistrationRepository registrations = mock(RegistrationRepository.class);
    private final EventService service = new EventService(
            events, organizations, tickets, fields, registrations, mock(ApplicationEventPublisher.class));

    @Test
    void registrationCannotExceedTicketCapacity() {
        Event event = new Event();
        event.id = 12L;
        event.name = "Design Day";
        TicketCategory ticket = new TicketCategory();
        ticket.id = 4L;
        ticket.eventId = event.id;
        ticket.capacity = 1;
        when(events.findPublicEvent("design-day")).thenReturn(Optional.of(event));
        when(tickets.lockById(ticket.id)).thenReturn(Optional.of(ticket));
        when(registrations.countByTicketCategoryId(ticket.id)).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.register("design-day", new ApiDtos.RegistrationRequest(ticket.id, Map.of())));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(registrations, never()).save(any());
    }

    @Test
    void organizationCannotLoadAnotherOrganizationsEvent() {
        when(events.findByIdAndOrganizationId(9L, 3L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.getEvent(3L, 9L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(events).findByIdAndOrganizationId(9L, 3L);
    }

    @Test
    void registrationRejectsInvalidNumberAndDateAnswers() {
        assertInvalidAnswer("NUMBER", "not-a-number");
        assertInvalidAnswer("DATE", "2026-02-31");
    }

    @Test
    void cancelledEventRejectsRegistrationsBeforeTicketLookup() {
        Event event = new Event();
        event.id = 12L;
        event.cancelled = true;
        event.closed = true;
        when(events.findPublicEvent("design-day")).thenReturn(Optional.of(event));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.register("design-day", new ApiDtos.RegistrationRequest(4L, Map.of())));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(tickets, fields, registrations);
    }

    @Test
    void deletingEmptyEventRemovesItsChildRowsFirst() {
        Event event = new Event();
        event.id = 12L;
        when(events.findByIdAndOrganizationId(3L, 7L)).thenReturn(Optional.of(event));

        assertEquals(List.of(), service.deleteEvent(7L, 3L));

        var deletionOrder = inOrder(fields, tickets, events);
        deletionOrder.verify(fields).deleteAllByEventId(12L);
        deletionOrder.verify(tickets).deleteAllByEventId(12L);
        deletionOrder.verify(events).delete(event);
    }

    @Test
    void eventWithRegistrationsCannotBeDeleted() {
        Event event = new Event();
        event.id = 12L;
        when(events.findByIdAndOrganizationId(3L, 7L)).thenReturn(Optional.of(event));
        when(registrations.countByEventId(12L)).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.deleteEvent(7L, 3L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(fields, never()).deleteAllByEventId(any());
        verify(tickets, never()).deleteAllByEventId(any());
        verify(events, never()).delete(any(Event.class));
    }

    private void assertInvalidAnswer(String type, String value) {
        Event event = new Event();
        event.id = 12L;
        event.name = "Design Day";
        TicketCategory ticket = new TicketCategory();
        ticket.id = 4L;
        ticket.eventId = event.id;
        ticket.capacity = 2;
        RegistrationField field = new RegistrationField();
        field.key = "answer";
        field.type = type;
        field.label = "Answer";
        field.options = List.of();
        when(events.findPublicEvent("design-day")).thenReturn(Optional.of(event));
        when(tickets.lockById(4L)).thenReturn(Optional.of(ticket));
        when(fields.findAllByEventIdOrderByPosition(event.id)).thenReturn(List.of(field));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.register("design-day",
                        new ApiDtos.RegistrationRequest(4L, Map.of("answer", value))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(registrations, never()).save(any());
    }
}
