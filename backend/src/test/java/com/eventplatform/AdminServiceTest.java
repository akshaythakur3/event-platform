package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AdminServiceTest {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final EventRepository events = mock(EventRepository.class);
    private final RegistrationRepository registrations = mock(RegistrationRepository.class);
    private final AdminService service = new AdminService(organizations, events, registrations);

    @Test
    void suspendingOrganizationDisablesItsAccess() {
        Organization organization = new Organization();
        organization.id = 7L;
        organization.name = "Northstar";
        organization.email = "admin@northstar.test";
        organization.createdAt = Instant.now();
        organization.active = true;
        when(organizations.findById(7L)).thenReturn(Optional.of(organization));

        ApiDtos.AdminOrganization result = service.setOrganizationActive(7L, false);

        assertEquals(false, organization.active);
        assertEquals(false, result.active());
    }

    @Test
    void missingOrganizationReturnsNotFound() {
        when(organizations.findById(9L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.setOrganizationActive(9L, false));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void cancellingPublishedEventKeepsItsPublicPageAvailableButClosed() {
        Organization organization = new Organization();
        organization.active = true;
        Event event = new Event();
        event.id = 5L;
        event.organization = organization;
        event.published = true;
        when(events.findById(5L)).thenReturn(Optional.of(event));

        ApiDtos.AdminEvent result = service.setEventState(5L, true, true, true);

        assertEquals(true, result.cancelled());
        assertEquals(true, result.published());
        assertEquals(true, result.closed());
    }
}
