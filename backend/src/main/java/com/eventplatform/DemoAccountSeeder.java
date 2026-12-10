package com.eventplatform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@Profile("local")
class DemoAccountSeeder implements ApplicationRunner {
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    DemoAccountSeeder(OrganizationRepository organizations, PasswordEncoder passwordEncoder,
                      @Value("${app.demo.email:demo@example.test}") String email,
                      @Value("${app.demo.password:GatherDemo123!}") String password) {
        this.organizations = organizations;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (organizations.findByEmailIgnoreCase(email).isPresent()) return;
        Organization demo = new Organization();
        demo.name = "Gather Demo Organization";
        demo.email = email;
        demo.phone = "5550100100";
        demo.passwordHash = passwordEncoder.encode(password);
        demo.description = "Local-only demonstration account.";
        demo.createdAt = Instant.now();
        organizations.save(demo);
    }
}
