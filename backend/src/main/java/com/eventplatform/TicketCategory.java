package com.eventplatform;

import jakarta.persistence.*;

@Entity
@Table(name = "ticket_categories")
class TicketCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "event_id", nullable = false)
    Long eventId;

    @Column(nullable = false, length = 80)
    String name;

    @Column(nullable = false)
    int capacity;

    protected TicketCategory() {}
}
