# Gather — Event Management & Registration

Gather is a small full-stack event platform for organizations. An organizer can sign up, create and publish a free event page, build the registration form, set ticket capacities, and manage the guest list.

## Stack

- **Java 17, Spring Boot, Spring Security, JPA, and Flyway** for a typed REST API, password hashing, authorization, and versioned schema.
- **PostgreSQL** for relational ownership and ticket data, with JSONB for configurable page sections and registration answers. This keeps event, ticket, and registration relationships explicit while allowing organizers to collect custom fields.
- **H2 local profile** for a persistent, zero-install local run; PostgreSQL remains the primary database and default profile.
- **Spring Mail over SMTP** for optional registration confirmations; provider credentials are configured through environment variables.
- **Local image storage** for event banners and organization/event logos, with uploaded files kept outside the database.
- **React, TypeScript, and Vite** for the responsive organizer dashboard and public event pages.

## Run locally

Requirements: Java 17+, Node.js 20+, and npm. The Maven Wrapper downloads the project's Maven version on its first run.

### Quick start on Windows

Run `start.bat` from the project directory (or use the Desktop shortcut). It starts the backend with the local H2 profile, starts the frontend, and opens the browser. H2 stores data locally in `backend/data/`, so Docker is not required for this mode.

The script copies `.env.example` to `.env` if needed. Replace `JWT_SECRET` with a random value at least 32 characters long before using the app outside local development. Uploaded banners and logos are stored in `backend/uploads/`.

### Platform admin

In the local profile, use the demo admin credentials listed below, or set `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` in `.env`. For the PostgreSQL profile, set `ADMIN_EMAIL` and a strong `ADMIN_PASSWORD`. Sign in through the normal sign-in form to open the platform admin dashboard. Admins can review organizations and event activity, suspend/reactivate an organization, and publish, close, or cancel events. Suspending an organization immediately invalidates its organizer API access and hides its public event pages. Admin credentials are configuration-only; there is no public admin signup.

### Email and event banners

Event banners, event logos, and organization logos accept PNG or JPEG files up to 5 MB. Files are stored under `backend/uploads/` and served from the app; `UPLOAD_DIR` can point to another local directory. Image bytes and dimensions are checked before storage. The Vite development server proxies both API calls and `/uploads` image requests to Spring Boot.

Registration confirmation emails use standard SMTP. For a Mailtrap sandbox, set `MAIL_ENABLED=true`, then copy its SMTP host, port, username, and password into `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, and `MAIL_PASSWORD`. Set `MAIL_AUTH=true`, `MAIL_STARTTLS=true`, and choose a sender in `MAIL_FROM`. Gmail or another SMTP provider can be used with that provider's SMTP settings. Keep credentials in `.env`; do not commit them. With `MAIL_ENABLED=false`, registration works without an SMTP account.

### PostgreSQL mode

The primary database is PostgreSQL. To use it, install/start Docker, copy `.env.example` to `.env`, then run:

```powershell
Copy-Item .env.example .env
docker compose up -d
```

In one terminal, start the API:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

In another terminal, start the web app:

```powershell
cd frontend
npm install
npm run dev
```

Start the backend without the `local` profile and the frontend with `npm run dev`. Open <http://localhost:5173>. The Vite development server forwards `/api` requests to Spring Boot on port 8080. Flyway applies the PostgreSQL schema when the backend starts.

## Main flow

1. Sign up as an organization, optionally upload its logo, and receive a 12-hour JWT. If the logo upload fails after account creation, sign in and retry from the dashboard. Organizer passwords are stored as BCrypt hashes.
2. Create an event with its date, venue, organizer, registration window, page sections, fields, and free ticket categories.
3. Preview the landing page, then save as a draft or publish. Public URLs use `/event/<readable-slug>`.
4. Visitors choose an available ticket, fill in the event's configurable form, and receive a confirmation ID.
5. Organizers search and filter the participant list, export the active filters as formula-safe CSV, and cancel or close events as needed.

## Data model

```text
organizations 1 ── * events 1 ── * ticket_categories
                       │
                       ├── * registration_fields
                       └── * registrations ── 1 ticket_categories
```

| Table | Important columns and relationships |
|---|---|
| `organizations` | Name, unique email, phone, BCrypt `password_hash`, active/suspended state, optional logo URL, created time. One organization owns many events. |
| `events` | `organization_id`, unique public slug, event date/time/location, publish/close/cancel state, registration window, page colors/font, JSONB landing-page sections, optional banner and logo URLs. |
| `ticket_categories` | `event_id`, name, positive capacity. Deleting an event cascades to its ticket categories. |
| `registration_fields` | `event_id`, unique field key per event, label/type/required/options/position. Options are JSONB. |
| `registrations` | Unique public confirmation ID, `event_id`, selected `ticket_category_id`, timestamp, JSONB answers keyed by the form field key. The answer values are kept with the registration if the form is later edited. |

`events.organization_id` owns each event. Organizer endpoints always scope event lookup by both event ID and the authenticated organization ID. Capacity is stored on each ticket category; event capacity is calculated as the sum of those capacities. Registration answer and page section JSONB columns keep configurable content flexible without weakening the relational ownership and ticket constraints.

## API overview

- `POST /api/auth/signup`, `POST /api/auth/login`
- `GET /api/dashboard`, `GET /api/events`
- `POST /api/events`, `GET /api/events/{id}`, `PUT /api/events/{id}`
- `PUT /api/events/{id}/banner`, `PUT /api/events/{id}/logo` (multipart field `file`, PNG/JPEG up to 5 MB)
- `PUT /api/organization/logo` (multipart field `file`, PNG/JPEG up to 5 MB)
- `DELETE /api/events/{id}` (only before the event has registrations)
- `PATCH /api/events/{id}/state`
- `GET /api/events/{id}/registrations`, `GET /api/events/{id}/registrations.csv` (optional `q`, `ticketId`, `from`, and `to` filters)
- `GET /api/public/events/{slug}`, `POST /api/public/events/{slug}/registrations`
- `GET /api/admin/overview`, `GET /api/admin/organizations`, `GET /api/admin/events`
- `PATCH /api/admin/organizations/{id}/status`, `PATCH /api/admin/events/{id}/state`

Organizer routes require `Authorization: Bearer <token>`. Public event routes do not.
Registration confirmation emails are sent after the registration commits when `MAIL_ENABLED=true`; SMTP errors are logged without losing a successful registration.

## Included and not included

Included: organization sign-up/login, optional organization logo upload during sign-up, organization-scoped event management, dashboard totals, a customizable landing-page layout with editable/reorderable sections, primary/accent colors and font selection, event logos, image banners with local previews, dynamic registration fields, free ticket categories and capacity checks, public publishing, event close/cancel controls, participant confirmation by email when SMTP is configured, per-event guest search/category/date filters, filtered CSV export, and a role-protected platform admin panel.

Intentionally left out to keep the take-home project focused: QR tickets, paid ticket checkout, drag-and-drop, file-upload registration fields, and analytics charts. There is no seeded account: create an organizer through the sign-up page. SMTP delivery requires the organizer to configure a provider account.

## Security and assumptions

- Passwords use BCrypt. JWTs are stateless; signing secrets belong in `.env` and must not be committed.
- Platform admins use separate role-scoped JWTs; admin endpoints cannot be reached with organizer tokens, and vice versa.
- Event and participant access is checked on the server for every organizer request.
- Registration validates required fields, email/phone formats, numeric/date values, configured choices, and ticket capacity on the server. A database row lock on the selected ticket serializes concurrent signups for that category.
- Registration closes when its configured end date passes, the organizer closes it, or a ticket category reaches capacity.
- All tickets are free. The event's maximum capacity is the sum of its ticket-category capacities.
- Existing ticket categories with registrations cannot be removed, and their capacity cannot be lowered below the number already registered.
- The displayed event time is the organizer-entered local time; registration dates use the backend server's local date.

## Demo credentials

The `local` profile creates these demo accounts when their email addresses are not already in the local database:

| Role | Email | Password |
|---|---|---|
| Organizer | `demo@example.test` | `GatherDemo123!` |
| Platform admin | `admin@example.test` | `AdminDemo123!` |

These are public, local-development credentials, not production secrets. Change them in `.env` using `DEMO_ORG_EMAIL`, `DEMO_ORG_PASSWORD`, `APP_ADMIN_EMAIL`, and `APP_ADMIN_PASSWORD` if needed. The organizer demo account is inserted only once and its password is BCrypt-hashed. For a clean local database, stop the app and remove `backend/data/`; this also deletes local events and registrations. The local profile uses H2 with Hibernate schema updates; the default PostgreSQL profile uses the checked-in Flyway migrations.

## Known issues and limitations

- The local profile and its published demo credentials are for development only; do not use them in production.
- The demo organizer is seeded without sample events or registrations; create them through the dashboard.
- Uploaded images use local disk storage. Configure durable storage before deploying to an environment with ephemeral disks.
- Confirmation email delivery requires a working SMTP provider. With mail disabled, registrations still succeed but no email is sent.
- Paid tickets, QR tickets, drag-and-drop section editing, file-upload registration fields, and analytics charts are not implemented.
- Automated browser end-to-end tests are not included; backend unit tests and the frontend production build are the available checks.

## Checks

Run backend tests from `backend/` with `.\mvnw.cmd test` (16 tests). Run the frontend TypeScript check and production bundle from `frontend/` with `npm run build`.
