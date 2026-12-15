CREATE TABLE notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(40) UNIQUE,
    recipient_user_id BIGINT NOT NULL,
    recipient_email VARCHAR(120) NOT NULL,
    type VARCHAR(40) NOT NULL,
    subject VARCHAR(150) NOT NULL,
    status ENUM('PENDING','SENT','FAILED') NOT NULL DEFAULT 'PENDING',
    error_message VARCHAR(255),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at DATETIME NULL
);
