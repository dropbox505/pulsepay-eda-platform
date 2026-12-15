-- V1__create_notification_records_table.sql
-- Creates the notification_records table for storing all notification events

CREATE TABLE IF NOT EXISTS notification_records (
    id                UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id   VARCHAR(255)    NOT NULL UNIQUE,
    account_id        VARCHAR(255),
    customer_id       VARCHAR(255),
    notification_type VARCHAR(50)     NOT NULL,
    subject           VARCHAR(500),
    message           TEXT,
    recipient         VARCHAR(255),
    status            VARCHAR(50)     NOT NULL DEFAULT 'PENDING',
    retry_count       INTEGER         NOT NULL DEFAULT 0,
    sent_at           TIMESTAMP,
    failure_reason    VARCHAR(1000),
    created_at        TIMESTAMP       NOT NULL DEFAULT NOW(),
    version           BIGINT          NOT NULL DEFAULT 0
);

-- Unique index on notification_id for fast idempotency checks
CREATE UNIQUE INDEX IF NOT EXISTS idx_notification_records_notification_id
    ON notification_records (notification_id);

-- Index on account_id for fetching all notifications for an account
CREATE INDEX IF NOT EXISTS idx_notification_records_account_id
    ON notification_records (account_id);

-- Index on status for retry scheduling queries
CREATE INDEX IF NOT EXISTS idx_notification_records_status
    ON notification_records (status);

-- Composite index for retry queries (status + retry_count)
CREATE INDEX IF NOT EXISTS idx_notification_records_status_retry
    ON notification_records (status, retry_count);

-- Index on customer_id
CREATE INDEX IF NOT EXISTS idx_notification_records_customer_id
    ON notification_records (customer_id);

-- Index on created_at for time-based queries
CREATE INDEX IF NOT EXISTS idx_notification_records_created_at
    ON notification_records (created_at DESC);

-- Comments for documentation
COMMENT ON TABLE notification_records IS 'Stores all notification events sent by the notification service';
COMMENT ON COLUMN notification_records.id IS 'Primary key - UUID auto-generated';
COMMENT ON COLUMN notification_records.notification_id IS 'Unique business identifier for idempotency';
COMMENT ON COLUMN notification_records.account_id IS 'Banking account ID associated with this notification';
COMMENT ON COLUMN notification_records.customer_id IS 'Customer ID associated with this notification';
COMMENT ON COLUMN notification_records.notification_type IS 'Type of notification: EMAIL, SMS, PUSH';
COMMENT ON COLUMN notification_records.subject IS 'Subject line for email notifications';
COMMENT ON COLUMN notification_records.message IS 'Full message body (HTML for email, plain text for SMS/PUSH)';
COMMENT ON COLUMN notification_records.recipient IS 'Destination address (email, phone number, device token)';
COMMENT ON COLUMN notification_records.status IS 'Current status: PENDING, SENT, FAILED, RETRYING';
COMMENT ON COLUMN notification_records.retry_count IS 'Number of retry attempts made';
COMMENT ON COLUMN notification_records.sent_at IS 'Timestamp when notification was successfully sent';
COMMENT ON COLUMN notification_records.failure_reason IS 'Reason for failure if status is FAILED';
COMMENT ON COLUMN notification_records.created_at IS 'Timestamp when record was created';
COMMENT ON COLUMN notification_records.version IS 'Optimistic locking version number';
