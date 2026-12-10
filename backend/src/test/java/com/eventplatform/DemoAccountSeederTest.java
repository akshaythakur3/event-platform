package com.eventplatform;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DemoAccountSeederTest {
    private final OrganizationRepository organizations = mock(OrganizationRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    @Test
    void createsDemoOrganizerWithHashedPassword() {
        when(organizations.findByEmailIgnoreCase("demo@example.test")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("GatherDemo123!")).thenReturn("bcrypt-hash");
        DemoAccountSeeder seeder = new DemoAccountSeeder(
                organizations, passwordEncoder, "demo@example.test", "GatherDemo123!");

        seeder.run(null);

        var saved = org.mockito.ArgumentCaptor.forClass(Organization.class);
        verify(organizations).save(saved.capture());
        assertEquals("Gather Demo Organization", saved.getValue().name);
        assertEquals("demo@example.test", saved.getValue().email);
        assertEquals("bcrypt-hash", saved.getValue().passwordHash);
        assertNotNull(saved.getValue().createdAt);
    }

    @Test
    void leavesAnExistingDemoAccountUntouched() {
        when(organizations.findByEmailIgnoreCase("demo@example.test"))
                .thenReturn(Optional.of(new Organization()));
        DemoAccountSeeder seeder = new DemoAccountSeeder(
                organizations, passwordEncoder, "demo@example.test", "GatherDemo123!");

        seeder.run(null);

        verify(organizations, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }
}
