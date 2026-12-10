package com.eventplatform;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
class JwtService {
    private final SecretKey key;
    private final Duration expiration;

    JwtService(@Value("${app.jwt.secret}") String secret,
               @Value("${app.jwt.expiration}") Duration expiration) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }

    String createOrganizerToken(Long organizationId, String email) {
        return createToken(email, "ORGANIZER", organizationId);
    }

    String createAdminToken(String email) {
        return createToken(email, "ADMIN", null);
    }

    private String createToken(String email, String role, Long organizationId) {
        Instant now = Instant.now();
        var token = Jwts.builder().subject(email).claim("role", role);
        if (organizationId != null) token.claim("organizationId", organizationId);
        return token
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)))
                .signWith(key)
                .compact();
    }

    Claims claims(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}
