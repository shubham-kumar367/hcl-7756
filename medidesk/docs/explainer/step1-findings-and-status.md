# Step 1 — Repository Findings & Implementation Status

> **Source of Truth Audit**: Derived by inspecting the actual codebase across `common/`, `services/*`, `frontend/`, `docker/`, Flyway migrations (`V1__init.sql` + `V2__*`), Git history (41 commits from `319a002` to `9435f01`), and comparing against `MediDesk_Project_Blueprint.pdf`.

---

## 1. Key Findings (Built System vs. Original Blueprint)

1. **Monorepo & Microservices Actually Built**:
   - Multi-module Maven monorepo (`pom.xml`) targeting Java 21 with `common` + 5 Spring Boot services: `api-gateway` (8080), `auth-service` (8081), `scheduling-service` (8082), `billing-service` (8083), and `notification-service` (8084), plus a React 18 + TypeScript (Vite) `frontend` (`:5173` dev / `:3000` Docker Nginx).
   - **Beyond the original "optional" scope**: `notification-service`, scheduled reminders (`ReminderJob`), OpenPDF A4 invoice generation, PDF download UI + backend, multipart HTML/PDF email delivery via Spring Mail + **Mailpit** (`1025`/`8025`), invoice snapshot columns (`V2__add_invoice_snapshots.sql`), and a full Light/Dark/System UI theme (`ThemeContext.tsx`, `useChartTheme.ts`) were all implemented.
2. **Git Timeline (6 Phases + Follow-ups = 41 commits)**:
   - Phase 1 (`319a002`–`1ae7bd2`): Monorepo, Docker MySQL+RabbitMQ, `common`, `auth-service`, `api-gateway`, initial React app.
   - Phase 2 (`e8bac0f`–`479db6c`): Admin doctor management, doctor search, `scheduling-service` availability, leaves, and slot generation UI.
   - Phase 3 (`dd43138`–`2187567`): Appointment booking, `slot_lock` double-booking guard, `AppointmentStatusPolicy`, history, cancel/reschedule, Feign+Resilience4j, 10-thread MySQL Testcontainer concurrency test, and booking UI.
   - Phase 4 (`a713d93`–`8770015`): After-commit RabbitMQ publisher, idempotent `billing-service` consumer (`processed_events` + `UNIQUE(appointment_id)`), discounts, payments, DLQ, and invoice UI.
   - Phase 5 (`c563c85`–`d85761a`): Role dashboards + Recharts (`AdminDashboard`, `DoctorDashboard`, `PatientDashboard`), daily & revenue reports, correlation ID MDC/headers, Actuator `/health` & `/info`, gateway `/internal` block.
   - Phase 6 (`8d020e6`–`9afe507`): Demo data seeders, `ReminderJob`, `notification-service`, full-stack Dockerfiles, Postman collections, README, architecture & ER docs.
   - Post-Phase 6 Enhancements (`6ccbec2`–`9435f01`): Light/Dark UI redesign (`ThemeProvider`, Bootstrap 5.3 themes, Recharts theme hook), admin name migration (`Shubham Kumar`), and full Invoice PDF generation/download + email attachment delivery via Mailpit + Vitest frontend tests.
3. **Important Blueprint vs. Built Gaps / Differences**:
   - **No general Admin User Management**: Blueprint Section 4 & 6 listed admin user management (`UserManagement`), but `auth-service` (`UserController.java`) only exposes `/api/users/me` and `/api/admin/doctors`; `frontend/src/features/admin/` only implements `DoctorManagement.tsx`.
   - **No CSV Report Export (FR15)**: Only JSON endpoints (`GET /api/reports/daily`, `GET /api/reports/revenue`) exist.
   - **No API Gateway Rate Limiting**: Gateway enforces JWT validation and `/internal/**` blocking, not request rate limiting; rate limiting exists only as a 30-second cooldown on `POST /api/invoices/{id}/resend-email`.
   - **Invoice `CANCELLED` / `REFUNDED` & Partial Payments**: `InvoiceStatus` enum includes `CANCELLED` and `REFUNDED`, and UI `StatusBadge` styles them, but `InvoiceService.recordPayment` rejects partial payments (`amount != totalAmount`) and no invoice cancellation/refund endpoint exists (`PENDING -> PAID` only).
   - **No CI Workflow or Cloud IaC**: `.github/workflows/ci.yml` (optional in blueprint) and AWS Terraform/deployment manifests do not exist in the repo; only local `docker/docker-compose.yml` is implemented.
   - **Transactional Outbox Not Implemented (Known Limitation)**: Events publish via `@TransactionalEventListener(phase = AFTER_COMMIT)`, which can lose an event if a service crashes between DB commit and RabbitMQ publish.
   - **Minor Doc Drift Found**: `docs/er-diagrams.md` references table/column names (`doctor_profiles`, `patient_profiles`, `booking_ref`, `invoice_number`) that differ from the actual Flyway schemas (`doctors`, `patients`, `appointment_no`, `invoice_no`). Our explainer PDF will use the real Flyway schema names.

---

## 2. Implementation Status Table

| Feature / Requirement | Status | Proof (Actual Files / Classes) | Notes |
|---|---|---|---|
| **User Register, Login & JWT (FR1)** | **Implemented** | `AuthController`, `AuthService`, `JwtUtil`, `LoginPage.tsx`, `RegisterPage.tsx` | HS256 JWT (1h default expiry), BCrypt hashing, `sub`/`email`/`role` claims |
| **4 Roles + RBAC + Object-Level Checks** | **Implemented** | `Role` enum, `SecurityConfig` (`@EnableMethodSecurity`), `AppointmentService.enforceReadAccess`, `InvoiceService.enforceReadAccess` | `PATIENT`, `DOCTOR`, `RECEPTIONIST`, `ADMIN`; gateway + service-level JWT validation |
| **Admin Doctor Management & Search (FR2)** | **Implemented** | `DoctorController`, `DoctorService`, `DoctorManagement.tsx`, `DoctorSearch.tsx` | Create/update doctor fee & `active` flag, filter by specialization |
| **Admin General User Management** | **Partial** | `UserController` (`/api/users/me`), `DoctorController` | Doctor onboarding exists; no `/api/admin/users` CRUD or `UserManagement` screen |
| **Doctor Availability, Leaves & Slots (FR3–FR4)** | **Implemented** | `AvailabilityController`, `LeaveController`, `SlotController`, `SlotService`, `AvailabilityEditor.tsx`, `LeaveManager.tsx`, `SlotPicker.tsx` | Weekday windows, leave dates, advance window (`30` days), future-slot check |
| **Booking & Double-Booking DB Guard (FR5)** | **Implemented** | `scheduling-service` `V1__init.sql` (`slot_lock` generated column + `UNIQUE uq_active_slot`), `AppointmentService.bookInternal`, `AppointmentConcurrencyTest` | Catches `DataIntegrityViolationException` -> HTTP `409`; tested with 10 threads |
| **Appointment Status Workflow & History (FR6)** | **Implemented** | `AppointmentStatusPolicy`, `AppointmentStatusHistory`, `StatusActions.tsx` | `BOOKED -> CONFIRMED -> CHECKED_IN -> COMPLETED`, plus `CANCELLED` & `NO_SHOW` |
| **Cancellation & Reschedule Rules (FR7)** | **Implemented** | `AppointmentService.enforceTwoHourRule`, `AppointmentService.reschedule` | Patient 2h cutoff; single-TX reschedule; slot freed when `status = 'CANCELLED'` (`slot_lock = NULL`) |
| **Scheduling -> Auth Feign + Resilience4j** | **Implemented** | `AuthServiceClient`, `AuthDoctorGateway`, `AuthDoctorGatewayResilienceTest` | Retry + CircuitBreaker fallback returning HTTP `503 Service Unavailable` |
| **Event-Driven Billing & Idempotency (FR8)** | **Implemented** | `AppointmentEventPublisher` (`AFTER_COMMIT`), `AppointmentEventListener`, `InvoiceCreationService`, `processed_events`, `UNIQUE(appointment_id)`, `BillingMessagingIntegrationTest` | Durable RabbitMQ queues, manual ACK, retry, DLQ (`billing.appointment.completed.dlq`) |
| **Discounts & Payment Recording (FR9)** | **Implemented** | `InvoiceService.applyDiscount`, `InvoiceService.recordPayment`, `InvoiceView.tsx`, `PaymentForm.tsx` | `BigDecimal` + `DECIMAL(10,2)`, 20% receptionist limit, `discount_approved_by`, full payment (`PENDING -> PAID`) |
| **Invoice Cancel / Refund & Partial Payments** | **Not implemented** | `InvoiceStatus` enum (`CANCELLED`/`REFUNDED`), `InvoiceService.recordPayment` | Enum values exist in schema/types, but no cancel/refund endpoint and partial payment is rejected |
| **Audit Trail (FR10)** | **Implemented** | `appointment_status_history` (`AppointmentStatusHistory`), `payments` (`received_by`), `invoices.discount_approved_by` | Records actor ID, old/new status, note, timestamp |
| **Invoice Snapshots & PDF Generation (FR13)** | **Implemented** | `billing-service` `V2__add_invoice_snapshots.sql`, `InvoicePdfService` (OpenPDF), `InvoiceController.downloadInvoicePdf`, `fileDownload.ts`, `InvoiceList.tsx`, `InvoiceView.tsx` | Stores `patient_name`, `doctor_name`, `specialization`, `appointment_no`, `slot_start`; fallback `"Not available"` for legacy rows |
| **Invoice Resend Email & Internal APIs** | **Implemented** | `InternalUserController`, `InternalInvoiceController`, `InternalTokenFilter`, `InvoiceService.resendInvoiceEmail`, `BillingPdfGateway` | Secured via `X-Internal-Token`; gateway blocks `/internal/**`; 30s resend cooldown (`429`) |
| **Notifications, Reminders & Mailpit (FR12)** | **Implemented** | `ReminderJob` (`@Scheduled`), `NotificationEventListener`, `NotificationService`, `NotificationFailureRecorder`, `V2__add_idempotency_key.sql`, `docker-compose.yml` (`mailpit`) | Consumes `appointment.*`, `invoice.created`, `invoice.paid`; sends HTML+PDF emails for invoices via Mailpit (`8025`/`1025`) |
| **Role Dashboards & Reports (FR11)** | **Implemented** | `ReportController`, `BillingReportController`, `PatientDashboard.tsx`, `DoctorDashboard.tsx`, `AdminDashboard.tsx` | Receptionist shares `AdminDashboard` daily metrics view with revenue charts gated to `ADMIN` |
| **CSV Report Export (FR15)** | **Not implemented** | `ReportController`, `BillingReportController` | Only JSON report APIs exist |
| **Gateway Security, CORS, Correlation ID & Actuator** | **Implemented** | `JwtAuthFilter`, `CorrelationIdFilter`, `GatewayConfig`, `GatewayErrorWebExceptionHandler`, `application.yml` (`health,info`) | Gateway blocks `/internal/**`, validates JWT, sets `X-Correlation-Id`, exposes `Content-Disposition` |
| **Gateway Rate Limiting** | **Not implemented** | `services/api-gateway` | Only per-invoice email resend cooldown exists in `billing-service` |
| **Automated Tests (Backend + Frontend)** | **Implemented** | `common` (4), `auth-service` (25), `scheduling-service` (50), `billing-service` (36), `notification-service` (10), `api-gateway` (8), `frontend` Vitest (4) | All 133 backend tests (incl. MySQL/RabbitMQ Testcontainers) + 4 Vitest UI tests ran and passed |
| **Docker Compose Stack & Local Deployment** | **Implemented** | `docker/docker-compose.yml`, service `Dockerfile`s, `frontend/nginx.conf`, `.env.example` | Full 9-container compose (MySQL, RabbitMQ, Mailpit, Gateway, 4 services, Nginx frontend) |
| **CI Pipeline & AWS Cloud Deployment** | **Not implemented** | Repo root (no `.github/`, no Terraform/AWS files) | Described only as a future/planned deployment strategy |
| **Transactional Outbox Pattern** | **Not implemented** | `AppointmentEventPublisher`, `InvoiceCreatedEventPublisher`, `InvoicePaidEventPublisher` | Uses `AFTER_COMMIT` hooks; documented as known limitation |
| **Light/Dark Theme System (Extra)** | **Implemented** | `frontend/src/styles/theme.css`, `ThemeContext.tsx`, `useChartTheme.ts`, `index.html` | Not in original blueprint; added with WCAG contrast tokens and Recharts support |
