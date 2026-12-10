package com.eventplatform;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "organizations")
class Organization {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, length = 120)
    String name;

    @Column(nullable = false, unique = true, length = 254)
    String email;

    @Column(nullable = false, length = 30)
    String phone;

    @Column(name = "password_hash", nullable = false, length = 100)
    String passwordHash;

    @Column(nullable = false)
    String description;

    @Column(nullable = false, columnDefinition = "boolean default true")
    boolean active = true;

    @Column(name = "logo_url", length = 500)
    String logoUrl;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    protected Organization() {}
}
