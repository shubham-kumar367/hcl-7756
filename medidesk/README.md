# MediDesk — Clinic Appointment and Billing Management System

MediDesk is a full-stack **microservices** application for clinic appointment scheduling, doctor availability management, billing/invoicing, and event-driven patient notifications. Designed with production-grade Spring Boot 3, Spring Cloud Gateway, RabbitMQ, MySQL 8 (database-per-service), and React + TypeScript.

---

## 1. Problem Statement

Small and mid-sized clinics frequently suffer from double-booked time slots under concurrent reception/patient requests, fragmented status tracking across bookings, manual invoice reconciliation after consultations, and tight coupling between patient records and billing ledgers.

MediDesk solves these problems with strict service boundaries, database-enforced concurrency guards, state-machine transition validation, and reliable asynchronous billing and notification pipelines.

---

## 2. Implemented Features

### Core Microservices & Business Rules
- **Authentication, RBAC & Profiles (`auth-service`)**:
  - JWT (HS256) authentication, BCrypt password hashing, patient self-registration, and admin doctor onboarding/updating.
  - Four roles (`PATIENT`, `DOCTOR`, `RECEPTIONIST`, `ADMIN`) validated at both the API Gateway and downstream services, plus object-level ownership checks in the service layer.
- **Scheduling, Availability & Concurrency Guard (`scheduling-service`)**:
  - Weekly doctor availability schedules, leave/holiday blocks, and dynamic slot generation (`GET /api/doctors/{id}/slots?date=...`) respecting lead time and booking window limits.
  - **Double-booking prevention**: MySQL 8 generated column `slot_lock` (`NULL` when `status = 'CANCELLED'`, otherwise `CONCAT(doctor_id, '#', DATE_FORMAT(slot_start, '%Y%m%d%H%i'))`) protected by a `UNIQUE` constraint and database transaction; duplicate bookings map to HTTP `409 Conflict` and re-booking cancelled slots succeeds cleanly.
  - **Appointment state machine**: `BOOKED -> CONFIRMED -> CHECKED_IN -> COMPLETED` (plus controlled `CANCELLED` and `NO_SHOW` transitions), persisted in `appointment_status_history`.
  - **Reschedule rules**: Patients/staff can reschedule active appointments within policy constraints while preserving audit history.
  - **Resilient inter-service calls**: OpenFeign calls to `auth-service` protected by Resilience4j Circuit Breaker & Retry, returning HTTP `503 Service Unavailable` when Auth is down.
  - **Reminder Scheduler**: `@Scheduled` cron job (`ReminderJob`) publishes `appointment.reminder` events for next-day `BOOKED`/`CONFIRMED` appointments.
  - **Patient Feedback & Doctor Ratings (`scheduling-service` + `scheduling_db`)**:
    - Patients can rate (`1..5`) and review (`<= 500` chars, control characters stripped) their own `COMPLETED` consultations once per appointment within a configurable `30`-day submission window (`feedback.submit-window-days` / `FEEDBACK_SUBMIT_WINDOW_DAYS`) and edit/delete within `7` days (`feedback.edit-window-days` / `FEEDBACK_EDIT_WINDOW_DAYS`).
    - Endpoints: `POST/GET/PUT/DELETE /api/appointments/{id}/feedback`, `GET /api/doctors/{doctorId}/rating`, `GET /api/doctors/ratings?doctorIds=...` (max 50), `GET /api/doctors/{doctorId}/feedback`, `PATCH /api/feedback/{id}/visibility`, `GET /api/admin/feedback`, and `GET /api/admin/feedback/summary`.
    - **Privacy & Moderation**: Public review lists (`/api/doctors/{doctorId}/feedback`) expose rating, comment text, date, and `"Verified patient"` only—never patient name or ID. Admins can moderate comments (`VISIBLE`/`HIDDEN`) without removing their star rating from the doctor's score.
    - **How Rating Is Calculated & Why `doctor_rating_summary` Exists**: Every rating (`VISIBLE` or `HIDDEN`) counts toward the doctor's sum, 1–5 star distribution, and 1-decimal rounded average (`RoundingMode.HALF_UP`; doctors with `0` ratings display `"No ratings yet"`). Maintaining `doctor_rating_summary` inside the same transaction via a pessimistic write lock (`SELECT ... FOR UPDATE`) + `INSERT IGNORE` row initialization prevents concurrent lost updates while giving Doctor Search fast O(1) bulk rating reads instead of aggregating the full `feedback` table per page load.
    - **UI Filtering Limitation**: On Doctor Search, **Sort by rating** and **Minimum rating** filter/sort client-side across the currently loaded page of doctors (`size=9`).
- **Event-Driven Idempotent Billing (`billing-service`)**:
  - Publishes `appointment.completed` only **after database commit** via `TransactionSynchronization.afterCommit()`.
  - Consumes `appointment.completed` from durable RabbitMQ queues with manual acknowledgment, exponential backoff retry, and dead-letter queue (`billing.appointment.completed.dlq`).
  - **Strictly once-only invoice generation**: guarded by `processed_events(event_id PK)` and `UNIQUE(appointment_id)` on `invoices`, storing patient/doctor/appointment snapshots (`V2__add_invoice_snapshots.sql`) so PDFs remain self-contained.
  - **Precision accounting & PDF generation**: all monetary math uses `BigDecimal` (`RoundingMode.HALF_UP`) and MySQL `DECIMAL(10,2)`. Supports receptionist/admin discounts, partial/full payments (`CASH`, `CARD`, `UPI`), OpenPDF A4 invoice generation (`GET /api/invoices/{id}/pdf`), rate-limited email resend (`POST /api/invoices/{id}/resend-email`), and emits `invoice.created` / `invoice.paid` events.
- **Asynchronous Notifications (`notification-service`)**:
  - Subscribes to `appointment.booked`, `appointment.cancelled`, `appointment.reminder`, `invoice.created`, and `invoice.paid` on `medidesk.events` (`notification.events.queue` + `notification.events.dlq`).
  - Resolves patient email/name via `/internal/users/{userId}/contact` (`auth-service`) and invoice PDF bytes via `/internal/invoices/{id}/pdf` (`billing-service`) over Resilience4j-protected Feign clients using a shared `X-Internal-Token`.
  - Sends multipart HTML + plain-text emails with the PDF attached via Spring Mail (`Mailpit` in local dev), guarded by idempotency keys `(type + invoiceId)` and per-type enable toggles (`INVOICE_CREATED_EMAIL_ENABLED`, `INVOICE_PAID_EMAIL_ENABLED`).
- **Role Dashboards & Analytics UI (`frontend`)**:
  - React + TypeScript SPA with Bootstrap 5 UI, React Hook Form + Zod validation, TanStack Query, Axios interceptors, protected role routes, and Recharts analytics dashboards (Admin revenue/no-show trends, Doctor daily schedule, Receptionist queue & billing desk, Patient self-service booking & invoices).
- **Observability & Developer Experience**:
  - Uniform error JSON `{timestamp, status, error, message, path, correlationId}` across gateway and services.
  - `X-Correlation-Id` MDC propagation (`[corr=...]`) in console logs, Spring Boot Actuator (`/actuator/health`, `/actuator/info`), OpenAPI/Swagger UI, and Postman collections.

---

## 3. Architecture & Ports

> Detailed Mermaid architecture and sequence diagrams are also available in [docs/architecture.md](docs/architecture.md).

```mermaid
flowchart LR
    UI["React + TypeScript SPA<br/>:3000 (Docker) / :5173 (Dev)"] -->|REST + Bearer JWT| GW["API Gateway :8080"]
    GW --> AUTH["Auth Service :8081"]
    GW --> SCHED["Scheduling Service :8082"]
    GW --> BILL["Billing Service :8083"]
    GW --> NOTIF["Notification Service :8084"]

    AUTH --> DB_A[("auth_db")]
    SCHED --> DB_S[("scheduling_db")]
    BILL --> DB_B[("billing_db")]
    NOTIF --> DB_N[("notification_db")]

    SCHED -->|Feign + Resilience4j| AUTH
    BILL -->|Feign + Resilience4j| AUTH
    NOTIF -->|Feign + Resilience4j /internal| AUTH
    NOTIF -->|Feign + Resilience4j /internal PDF| BILL
    NOTIF -->|SMTP :1025| MAILPIT["Mailpit UI :8025"]

    SCHED -->|After-Commit Publish| RMQ[["RabbitMQ :5672 / :15672"]]
    RMQ -->|appointment.completed + DLQ| BILL
    RMQ -->|booked, cancelled, reminder, invoice.created, invoice.paid| NOTIF
```

| Component | Port | Database / Store | Role |
|---|---:|---|---|
| Frontend SPA (Nginx / Vite) | `3000` (Docker) / `5173` (Dev) | — | Role-based web UI |
| API Gateway | `8080` | — | Routing, CORS, JWT filter, `X-Correlation-Id` |
| Auth Service | `8081` | `auth_db` (MySQL 8) | Users, JWT, patient & doctor profiles, `/internal` contact |
| Scheduling Service | `8082` | `scheduling_db` (MySQL 8) | Availability, leaves, slots, appointments, reminders |
| Billing Service | `8083` | `billing_db` (MySQL 8) | Invoices, discounts, payments, PDFs, revenue reports |
| Notification Service | `8084` | `notification_db` (MySQL 8) | Notification audit logs & PDF email delivery |
| MySQL 8 | `3307` (Host) / `3306` (Docker net) | 4 isolated DBs | Service-owned Flyway schemas |
| RabbitMQ (`management`) | `5672` / `15672` | — | Topic exchange `medidesk.events` + durable queues/DLQs |
| Mailpit (`axllent/mailpit`) | `1025` (SMTP) / `8025` (UI) | — | Local development email inbox & SMTP catcher |

---

## 4. Tech Stack

- **Backend**: Java 21, Spring Boot 3.5.x, Spring Cloud Gateway, Spring Cloud OpenFeign, Resilience4j, Spring Data JPA, Spring Security (JJWT 0.12.6), Bean Validation, Flyway, Spring AMQP (RabbitMQ), Springdoc OpenAPI, Spring Boot Actuator.
- **Database & Messaging**: MySQL 8.0, RabbitMQ 3.x (management).
- **Frontend**: React 18, TypeScript, Vite, React Router, TanStack Query, React Hook Form, Zod, Axios, Bootstrap 5, Recharts.
- **Testing & Packaging**: JUnit 5, Mockito, MockMvc, Testcontainers (MySQL + RabbitMQ), Multi-stage Dockerfiles, Docker Compose.

---

## 5. Database Design (Database-per-Service)

Each microservice owns its schema exclusively with zero cross-service foreign keys. See [docs/er-diagrams.md](docs/er-diagrams.md) for all four ER diagrams (`auth_db`, `scheduling_db`, `billing_db`, `notification_db`).

---

## 6. Event Flow, Swagger UI & Postman

1. Completing an appointment (`PATCH /api/appointments/{id}/status`) commits `COMPLETED` status to `scheduling_db` and registers a `TransactionSynchronization.afterCommit()` callback to publish `AppointmentCompletedEvent` to exchange `medidesk.events` (`appointment.completed`).
2. `billing-service` consumes the event on `billing.appointment.completed.queue` (manual ACK, 3 retries, DLQ `billing.appointment.completed.dlq`), checks `processed_events` and unique `appointment_id`, inserts a `PENDING` invoice with snapshot metadata (`patient_name`, `doctor_name`, `specialization`, `appointment_no`, `slot_start`) and `5.0%` configurable tax, and publishes `invoice.created`. Recording full payment transitions the invoice to `PAID` and publishes `invoice.paid`.
3. `notification-service` consumes `appointment.booked`, `appointment.cancelled`, `appointment.reminder`, `invoice.created`, and `invoice.paid` on `notification.events.queue`. For invoice events, it fetches the patient's email via `/internal/users/{userId}/contact` and the A4 invoice PDF via `/internal/invoices/{id}/pdf`, enforces idempotency by `(type + invoiceId)`, and sends an HTML + plain-text email with `invoice-<invoice_no>.pdf` attached to Mailpit (`http://localhost:8025`).

### Swagger / OpenAPI Docs
- Auth Service: `http://localhost:8081/swagger-ui.html`
- Scheduling Service: `http://localhost:8082/swagger-ui.html`
- Billing Service: `http://localhost:8083/swagger-ui.html`
- Notification Service: `http://localhost:8084/swagger-ui.html`

### Postman Collections
Import the environment and collections from `docs/postman/`:
- [`MediDesk.postman_environment.json`](docs/postman/MediDesk.postman_environment.json)
- [`auth-service.postman_collection.json`](docs/postman/auth-service.postman_collection.json)
- [`scheduling-service.postman_collection.json`](docs/postman/scheduling-service.postman_collection.json)
- [`billing-service.postman_collection.json`](docs/postman/billing-service.postman_collection.json)
- [`notification-service.postman_collection.json`](docs/postman/notification-service.postman_collection.json)

---

## 7. Quick Start (Full Stack with Docker Compose)

1. Copy `.env.example` to `.env` (never commit `.env`):
   ```powershell
   Copy-Item .env.example .env
   ```
2. Build and start all 9 containers (MySQL, RabbitMQ, Mailpit, 4 microservices, API Gateway, React Frontend):
   ```powershell
   docker compose -f docker/docker-compose.yml up --build -d
   ```
3. Wait until `docker compose -f docker/docker-compose.yml ps` reports services healthy, then open:
   - **Frontend UI**: `http://localhost:3000`
   - **API Gateway**: `http://localhost:8080`
   - **RabbitMQ Management UI**: `http://localhost:15672` (`guest` / `guest`)
   - **Mailpit Email Inbox UI**: `http://localhost:8025` (SMTP `localhost:1025`)

> **Deploying to AWS?** Follow the production EC2 + Docker Compose + Terraform guide in [docs/aws-deployment.md](docs/aws-deployment.md) using the manifests in `deploy/aws/`.

### Local Development Mode (Infra in Docker, Apps via Maven / Vite)
```powershell
docker compose -f docker/docker-compose.yml up -d mysql rabbitmq mailpit
.\mvnw.cmd -pl services/auth-service -am spring-boot:run
.\mvnw.cmd -pl services/scheduling-service -am spring-boot:run
.\mvnw.cmd -pl services/billing-service -am spring-boot:run
.\mvnw.cmd -pl services/notification-service -am spring-boot:run
.\mvnw.cmd -pl services/api-gateway -am spring-boot:run
cd frontend; npm install; npm run dev
```

### Invoice PDF & Email Environment Variables (`.env.example`)
| Variable | Default (Local / Mailpit) | Purpose |
|---|---|---|
| `INTERNAL_SERVICE_TOKEN` | `medidesk-internal-service-token-change-in-prod` | Shared `X-Internal-Token` protecting `/internal/**` endpoints |
| `BILLING_SERVICE_URL` | `http://localhost:8083` (`http://billing-service:8083` in Docker) | Base URL for Notification -> Billing Feign PDF requests |
| `INVOICE_RESEND_COOLDOWN_SECONDS` | `30` | Per-invoice cooldown for `POST /api/invoices/{id}/resend-email` |
| `MAIL_ENABLED` | `true` | Enables Spring Mail SMTP delivery (Mailpit by default) |
| `MAIL_HOST` / `MAIL_PORT` | `localhost` / `1025` (`mailpit` in Docker) | SMTP host and port |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | _(empty)_ | SMTP credentials (leave empty for local Mailpit) |
| `MAIL_FROM` | `no-reply@medidesk.local` | Sender address on notification emails |
| `INVOICE_CREATED_EMAIL_ENABLED` | `true` | Toggle "Invoice generated" email on `invoice.created` |
| `INVOICE_PAID_EMAIL_ENABLED` | `true` | Toggle "Payment receipt" email on `invoice.paid` |

### Testing Invoice PDF Download & Email Delivery
1. Open Mailpit at `http://localhost:8025` (after starting `mailpit` / full Docker stack).
2. Log in to MediDesk UI (`patient@medidesk.local` or `reception@medidesk.local` / `MediDesk@123`) and navigate to **Invoices**.
3. Click **Download PDF** on any row or on the Invoice Detail page to download `invoice-<invoice_no>.pdf`.
4. Complete an appointment (or record a full payment on a `PENDING` invoice) — Mailpit immediately receives the **"Your MediDesk invoice ..."** or **"Payment receipt"** email with `invoice-<invoice_no>.pdf` attached. Staff (`RECEPTIONIST` / `ADMIN`) can also click **Email me a copy** on an invoice detail page (`POST /api/invoices/{id}/resend-email`).

---

## 8. Seeded Demo Data

When `SEED_DEMO_DATA=true` (enabled by default), idempotent startup seeders populate fictional data across all services (`auth_db`, `scheduling_db`, `billing_db`):

- **Password for all seeded demo accounts**: `MediDesk@123` (or `DEMO_USER_PASSWORD` env var)

| Role | Email | Notes |
|---|---|---|
| `ADMIN` | `admin@medidesk.local` | Shubham Kumar — manages doctors & clinic reports |
| `RECEPTIONIST` | `reception@medidesk.local` | Priya Nair — check-in, desk booking, discounts & payments |
| `DOCTOR` | `dr.sharma@medidesk.local` | Dr. Vikram Sharma (`doctorId=1`, General Medicine, INR 500.00 fee) |
| `DOCTOR` | `dr.kapoor@medidesk.local` | Dr. Ananya Kapoor (`doctorId=2`, Pediatrics, INR 650.00 fee) |
| `PATIENT` | `patient@medidesk.local` | Rohan Verma (`patientId=1`) |
| `PATIENT` | `patient2@medidesk.local` | Neha Joshi (`patientId=2`) |

> **Demo Tax Note**: Invoices apply a configurable flat `TAX_PERCENTAGE` (default `5.0%` for demonstration) via `billing.tax-percentage`.

---

## 9. Running Tests

Run unit, MockMvc controller, and Testcontainers integration tests (ensure Docker is running and stop dev containers if system memory is constrained):

```powershell
.\mvnw.cmd test
cd frontend; npm test; npm run build
```

Key verification suites include:
- `SlotServiceTest` — availability windows, leave exclusions, existing booking filtering.
- `AppointmentConcurrencyTest` (MySQL 8 Testcontainer) — 10-thread concurrent booking race on the same slot (1 succeeds with HTTP `201`, 9 receive `409 Conflict`), plus re-booking after cancellation.
- `BillingMessagingIntegrationTest` (MySQL 8 + RabbitMQ Testcontainers) — end-to-end RabbitMQ consumption and duplicate `eventId` idempotency guard.
- `InvoicePdfServiceTest` & `InvoiceControllerTest` — A4 PDF rendering (`%PDF`, `PENDING`/`PAID` variants, missing-snapshot fallback) and RBAC/object-level authorization (`200`/`401`/`403`/`404`).
- `InternalUserControllerTest` & `InternalInvoiceControllerTest` — internal token (`X-Internal-Token`) enforcement on `/internal/**` endpoints.
- `AuthDoctorGatewayResilienceTest` & `BillingPdfGatewayResilienceTest` — Resilience4j circuit breaker / retry / fallback behavior when downstream services fail.
- `ReminderJobTest`, `NotificationServiceTest`, & `NotificationEventListenerTest` — scheduled reminder publishing, PDF-attached email delivery, duplicate-event idempotency, and `FAILED` recording on mail error.
- `InvoiceDownload.test.tsx` (Vitest + React Testing Library) — PDF blob download request, object URL revocation, friendly `403`/network error handling, and staff-only `"Email me a copy"` button.

---

## 10. Key Design Decisions & Future Work

### Design Decisions
- **Generated Column `slot_lock` instead of soft locks**: Keeps booking uniqueness atomic inside MySQL without distributed locks while automatically freeing slots on cancellation.
- **`fee_snapshot` in `appointments`**: Preserves historical consultation pricing even if an admin updates a doctor's fee later.
- **Database-per-Service without cross-DB joins**: Enforces independent deployment and data ownership; read enrichment happens over cached/resilient Feign lookups.

### Limitations & Future Work
- **Transactional Outbox Pattern**: Currently RabbitMQ events publish in `afterCommit()`. Production scale would benefit from an outbox table + CDC/poller to eliminate the post-commit broker-down window.
- **Refresh Tokens & Token Revocation**: Short-lived access tokens + Redis/DB refresh token rotation.
- **Real External SMTP / SMS / WhatsApp Providers**: Plug external SMTP credentials into `MAIL_*` env vars or add SMS/WhatsApp providers in `notification-service`.
- **Patient Profile Editing & Consolidated Account Statements**: Self-service profile editing and multi-visit account summaries.

---

## 11. Author & License

Built as a final-year B.Tech CSE microservices portfolio project. Fictional demo data only. Licensed under the MIT License.
