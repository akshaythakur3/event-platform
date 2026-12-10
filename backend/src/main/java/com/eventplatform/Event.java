package com.eventplatform;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Entity
@Table(name = "events")
class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    Organization organization;

    @Column(nullable = false, length = 160)
    String name;

    @Column(nullable = false, unique = true, length = 180)
    String slug;

    @Column(nullable = false)
    String description;

    @Column(nullable = false, length = 80)
    String category;

    @Column(name = "event_date", nullable = false)
    LocalDate eventDate;

    @Column(name = "start_time", nullable = false)
    LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    LocalTime endTime;

    @Column(nullable = false, length = 240)
    String venue;

    @Column(nullable = false)
    boolean online;

    @Column(name = "organizer_name", nullable = false, length = 120)
    String organizerName;

    @Column(name = "contact_email", nullable = false, length = 254)
    String contactEmail;

    @Column(name = "registration_start")
    LocalDate registrationStart;

    @Column(name = "registration_end")
    LocalDate registrationEnd;

    @Column(nullable = false)
    boolean published;

    @Column(nullable = false)
    boolean closed;

    @Column(nullable = false, columnDefinition = "boolean default false")
    boolean cancelled;

    @Column(name = "page_heading", nullable = false, length = 180)
    String pageHeading;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    List<ApiDtos.SectionInput> sections;

    @Column(name = "primary_color", nullable = false, length = 7)
    String primaryColor;

    @Column(name = "accent_color", nullable = false, length = 7)
    String accentColor;

    @Column(name = "banner_url", length = 500)
    String bannerUrl;

    @Column(name = "logo_url", length = 500)
    String logoUrl;

    @Column(name = "font_family", nullable = false, length = 40, columnDefinition = "varchar(40) default 'Manrope'")
    String fontFamily = "Manrope";

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    protected Event() {}
}
