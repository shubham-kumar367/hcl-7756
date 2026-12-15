# MediDesk Database Schemas (Database-per-Service)

No cross-service foreign keys exist anywhere in MediDesk. Services store remote entity IDs (`doctor_id`, `patient_id`, `appointment_id`) plus immutable snapshots such as `fee_snapshot`.

## 1. `auth_db` (`auth-service`)

```mermaid
erDiagram
    users ||--o| doctor_profiles : "has optional"
    users ||--o| patient_profiles : "has optional"

    users {
        BIGINT id PK
        VARCHAR(100) full_name
        VARCHAR(120) email UK
        VARCHAR(255) password_hash
        ENUM role "PATIENT, DOCTOR, RECEPTIONIST, ADMIN"
        VARCHAR(20) phone
        BOOLEAN active
        DATETIME created_at
        DATETIME updated_at
    }

    doctor_profiles {
        BIGINT id PK
        BIGINT user_id UK,FK
        VARCHAR(80) specialization
        VARCHAR(120) qualification
        INT experience_years
        DECIMAL(10_2) consultation_fee
        BOOLEAN active
    }

    patient_profiles {
        BIGINT id PK
        BIGINT user_id UK,FK
        DATE date_of_birth
        ENUM gender
        VARCHAR(20) emergency_contact
    }
```

## 2. `scheduling_db` (`scheduling-service`)

```mermaid
erDiagram
    appointments ||--o{ appointment_status_history : "logs transitions"

    doctor_availability {
        BIGINT id PK
        BIGINT doctor_id
        TINYINT day_of_week
        TIME start_time
        TIME end_time
        INT slot_minutes
    }

    doctor_leaves {
        BIGINT id PK
        BIGINT doctor_id
        DATE leave_date
        VARCHAR(150) reason
    }

    appointments {
        BIGINT id PK
        VARCHAR(32) booking_ref UK
        BIGINT doctor_id
        BIGINT patient_id
        DATETIME slot_start
        DATETIME slot_end
        VARCHAR(64) slot_lock "GENERATED: NULL if CANCELLED"
        ENUM status "BOOKED, CONFIRMED, CHECKED_IN, COMPLETED, CANCELLED, NO_SHOW"
        DECIMAL(10_2) fee_snapshot
        VARCHAR(255) reason
        DATETIME created_at
        DATETIME updated_at
    }

    appointment_status_history {
        BIGINT id PK
        BIGINT appointment_id FK
        VARCHAR(20) old_status
        VARCHAR(20) new_status
        BIGINT changed_by_user_id
        VARCHAR(255) note
        DATETIME changed_at
    }
```

## 3. `billing_db` (`billing-service`)

```mermaid
erDiagram
    invoices ||--o{ payments : "receives"

    invoices {
        BIGINT id PK
        VARCHAR(32) invoice_number UK
        BIGINT appointment_id UK
        BIGINT patient_id
        BIGINT doctor_id
        DECIMAL(10_2) subtotal
        DECIMAL(10_2) discount_amount
        DECIMAL(10_2) tax_amount
        DECIMAL(10_2) total_amount
        ENUM status "UNPAID, PARTIAL, PAID, VOID"
        DATETIME issued_at
        DATETIME updated_at
    }

    payments {
        BIGINT id PK
        BIGINT invoice_id FK
        DECIMAL(10_2) amount
        ENUM method "CASH, CARD, UPI"
        VARCHAR(60) transaction_ref
        BIGINT recorded_by_user_id
        DATETIME paid_at
    }

    processed_events {
        VARCHAR(64) event_id PK
        VARCHAR(80) event_type
        DATETIME processed_at
    }
```

## 4. `notification_db` (`notification-service`)

```mermaid
erDiagram
    notifications {
        BIGINT id PK
        VARCHAR(40) event_id UK
        BIGINT recipient_user_id
        VARCHAR(120) recipient_email
        VARCHAR(40) type
        VARCHAR(150) subject
        ENUM status "PENDING, SENT, FAILED"
        VARCHAR(255) error_message
        DATETIME created_at
        DATETIME sent_at
    }
```
