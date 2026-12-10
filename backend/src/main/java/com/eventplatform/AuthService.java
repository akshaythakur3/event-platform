package com.eventplatform;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;

@Service
class AuthService {
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String adminEmail;
    private final String adminPassword;

    AuthService(OrganizationRepository organizations, PasswordEncoder passwordEncoder, JwtService jwtService,
                @Value("${app.admin.email:}") String adminEmail,
                @Value("${app.admin.password:}") String adminPassword) {
        this.organizations = organizations;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.adminEmail = adminEmail.trim();
        this.adminPassword = adminPassword;
    }

    @Transactional
    ApiDtos.AuthResponse signup(ApiDtos.SignupRequest request) {
        if ((!adminEmail.isBlank() && adminEmail.equalsIgnoreCase(request.email().trim()))
                || organizations.findByEmailIgnoreCase(request.email()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        Organization organization = new Organization();
        organization.name = request.name().trim();
        organization.email = request.email().trim().toLowerCase();
        organization.phone = request.phone().trim();
        organization.passwordHash = passwordEncoder.encode(request.password());
        organization.description = request.description() == null ? "" : request.description().trim();
        organization.createdAt = Instant.now();
        organizations.save(organization);
        return response(organization);
    }

    ApiDtos.AuthResponse login(ApiDtos.LoginRequest request) {
        if (!adminEmail.isBlank() && !adminPassword.isBlank()
                && adminEmail.equalsIgnoreCase(request.email().trim())
                && MessageDigest.isEqual(adminPassword.getBytes(StandardCharsets.UTF_8),
                        request.password().getBytes(StandardCharsets.UTF_8))) {
            return new ApiDtos.AuthResponse(
                    jwtService.createAdminToken(adminEmail), "Platform Admin", adminEmail, "ADMIN", null);
        }
        Organization organization = organizations.findByEmailIgnoreCase(request.email())
                .filter(account -> account.active)
                .filter(account -> passwordEncoder.matches(request.password(), account.passwordHash))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        return response(organization);
    }

    private ApiDtos.AuthResponse response(Organization organization) {
        return new ApiDtos.AuthResponse(
                jwtService.createOrganizerToken(organization.id, organization.email),
                organization.name, organization.email, "ORGANIZER", organization.logoUrl);
    }
}
