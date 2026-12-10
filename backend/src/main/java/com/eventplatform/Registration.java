package com.eventplatform;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.Map;

@Entity
@Table(name = "registrations")
class Registration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "public_id", nullable = false, unique = true, length = 36)
    String publicId;

    @Column(name = "event_id", nullable = false)
    Long eventId;

    @Column(name = "ticket_category_id", nullable = false)
    Long ticketCategoryId;

    @Column(name = "registered_at", nullable = false)
    Instant registeredAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    Map<String, String> answers;

    protected Registration() {}
}
