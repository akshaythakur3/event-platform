package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtService jwtService = mock(JwtService.class);

    @Test
    void configuredPlatformAdminGetsAdminRole() {
        AuthService service = new AuthService(organizations, passwordEncoder, jwtService,
                "admin@example.test", "admin-secret");
        when(jwtService.createAdminToken("admin@example.test")).thenReturn("admin-token");

        ApiDtos.AuthResponse response = service.login(
                new ApiDtos.LoginRequest("ADMIN@example.test", "admin-secret"));

        assertEquals("ADMIN", response.role());
        assertEquals("admin-token", response.token());
        verifyNoInteractions(organizations, passwordEncoder);
    }

    @Test
    void suspendedOrganizationCannotLogIn() {
        AuthService service = new AuthService(organizations, passwordEncoder, jwtService, "", "");
        Organization organization = new Organization();
        organization.active = false;
        organization.createdAt = Instant.now();
        when(organizations.findByEmailIgnoreCase("suspended@example.test"))
                .thenReturn(Optional.of(organization));

        assertThrows(ResponseStatusException.class, () -> service.login(
                new ApiDtos.LoginRequest("suspended@example.test", "password")));
        verifyNoInteractions(passwordEncoder);
    }
}
