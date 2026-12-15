ALTER TABLE notifications
    ADD COLUMN invoice_id BIGINT NULL AFTER event_id,
    ADD COLUMN idempotency_key VARCHAR(80) NULL UNIQUE AFTER type;
