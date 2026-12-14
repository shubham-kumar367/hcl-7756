ALTER TABLE invoices
    ADD COLUMN patient_name VARCHAR(100) NULL AFTER doctor_id,
    ADD COLUMN doctor_name VARCHAR(100) NULL AFTER patient_name,
    ADD COLUMN specialization VARCHAR(80) NULL AFTER doctor_name,
    ADD COLUMN appointment_no VARCHAR(24) NULL AFTER specialization,
    ADD COLUMN slot_start DATETIME NULL AFTER appointment_no;
