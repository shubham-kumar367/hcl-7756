# MediDesk System Architecture

## Service Topology & Data Isolation

```mermaid
flowchart LR
    UI["React + TypeScript SPA<br/>Nginx :3000 / Vite :5173"] -->|HTTPS / REST + Bearer JWT| GW["API Gateway<br/>Spring Cloud Gateway :8080<br/>CORS, JWT Filter, Correlation ID"]

    GW -->|/api/auth, /api/users, /api/doctors, /api/patients, /api/admin/doctors| AUTH["Auth Service :8081"]
    GW -->|/api/doctors/*/availability, leaves, slots, /api/appointments, /api/reports/daily| SCHED["Scheduling Service :8082"]
    GW -->|/api/invoices/**, /api/reports/revenue| BILL["Billing Service :8083"]
    GW -->|/api/notifications/**| NOTIF["Notification Service :8084"]

    AUTH --> DB_A[("auth_db<br/>MySQL 8")]
    SCHED --> DB_S[("scheduling_db<br/>MySQL 8")]
    BILL --> DB_B[("billing_db<br/>MySQL 8")]
    NOTIF --> DB_N[("notification_db<br/>MySQL 8")]

    SCHED -->|OpenFeign + Resilience4j CB & Retry<br/>X-Internal-Token| AUTH
    BILL -->|OpenFeign + Resilience4j| AUTH
    NOTIF -->|OpenFeign + Resilience4j| AUTH

    SCHED -->|After-Commit Publish<br/>medidesk.events Topic Exchange| RMQ[["RabbitMQ<br/>:5672 / UI :15672"]]
    RMQ -->|appointment.completed<br/>billing.appointment.completed.queue + DLQ| BILL
    RMQ -->|appointment.booked, cancelled, reminder & invoice.paid<br/>notification.events.queue + DLQ| NOTIF
```

## Asynchronous Appointment-to-Billing & Notification Sequence

```mermaid
sequenceDiagram
    actor Staff as Doctor / Receptionist
    participant GW as API Gateway
    participant SCHED as Scheduling Service
    participant DB_S as scheduling_db
    participant RMQ as RabbitMQ (medidesk.events)
    participant BILL as Billing Service
    participant DB_B as billing_db
    participant NOTIF as Notification Service

    Staff->>GW: PATCH /api/appointments/{id}/status {COMPLETED}
    GW->>SCHED: Forward + JWT + X-Correlation-Id
    SCHED->>DB_S: Update appointment + insert status_history (TX)
    DB_S-->>SCHED: Transaction Committed
    SCHED-->>GW: 200 OK (AppointmentResponse)
    SCHED->>RMQ: Publish appointment.completed (TransactionSynchronization.afterCommit)

    RMQ->>BILL: Deliver AppointmentCompletedEvent (Manual ACK)
    BILL->>DB_B: Check processed_events & unique appointment_id
    DB_B-->>BILL: Insert INVOICE (PENDING) + processed_events + BasicAck

    Note over BILL,NOTIF: Payments trigger invoice.paid on medidesk.events;<br/>Booking/Cancellation/Reminder events notify patients directly
    RMQ->>NOTIF: Deliver event to notification.events.queue
    NOTIF->>NOTIF: Persist Notification log (SENT / FAILED) + BasicAck
```
