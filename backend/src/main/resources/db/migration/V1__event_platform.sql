CREATE TABLE organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    phone VARCHAR(30) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE events (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id),
    name VARCHAR(160) NOT NULL,
    slug VARCHAR(180) NOT NULL UNIQUE,
    description TEXT NOT NULL,
    category VARCHAR(80) NOT NULL,
    event_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    venue VARCHAR(240) NOT NULL,
    online BOOLEAN NOT NULL DEFAULT false,
    organizer_name VARCHAR(120) NOT NULL,
    contact_email VARCHAR(254) NOT NULL,
    registration_start DATE,
    registration_end DATE,
    published BOOLEAN NOT NULL DEFAULT false,
    closed BOOLEAN NOT NULL DEFAULT false,
    page_heading VARCHAR(180) NOT NULL,
    sections JSONB NOT NULL DEFAULT '[]'::jsonb,
    primary_color VARCHAR(7) NOT NULL DEFAULT '#5b5bd6',
    accent_color VARCHAR(7) NOT NULL DEFAULT '#e8a64b',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (end_time > start_time),
    CHECK (registration_end IS NULL OR registration_start IS NULL OR registration_end >= registration_start)
);

CREATE INDEX events_organization_id_idx ON events(organization_id);

CREATE TABLE ticket_categories (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    capacity INTEGER NOT NULL CHECK (capacity > 0)
);

CREATE TABLE registration_fields (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    field_key VARCHAR(60) NOT NULL,
    label VARCHAR(100) NOT NULL,
    field_type VARCHAR(20) NOT NULL,
    required BOOLEAN NOT NULL DEFAULT false,
    options JSONB NOT NULL DEFAULT '[]'::jsonb,
    position INTEGER NOT NULL,
    UNIQUE (event_id, field_key)
);

CREATE TABLE registrations (
    id BIGSERIAL PRIMARY KEY,
    public_id VARCHAR(36) NOT NULL UNIQUE,
    event_id BIGINT NOT NULL REFERENCES events(id),
    ticket_category_id BIGINT NOT NULL REFERENCES ticket_categories(id),
    registered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    answers JSONB NOT NULL
);

CREATE INDEX registrations_event_id_idx ON registrations(event_id, registered_at DESC);
CREATE INDEX registrations_ticket_category_id_idx ON registrations(ticket_category_id);
