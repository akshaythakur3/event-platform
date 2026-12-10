package com.eventplatform;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.List;

@Entity
@Table(name = "registration_fields")
class RegistrationField {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "event_id", nullable = false)
    Long eventId;

    @Column(name = "field_key", nullable = false, length = 60)
    String key;

    @Column(nullable = false, length = 100)
    String label;

    @Column(name = "field_type", nullable = false, length = 20)
    String type;

    @Column(nullable = false)
    boolean required;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    List<String> options;

    @Column(nullable = false)
    int position;

    protected RegistrationField() {}
}
