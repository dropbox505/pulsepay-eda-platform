-- V3: Create outbox_events table
-- Implements the Transactional Outbox Pattern for guaranteed event delivery

CREATE TABLE outbox_events (
    id              UUID        NOT NULL DEFAULT gen_random_uuid(),
    aggregate_id    VARCHAR(100) NOT NULL,
    aggregate_type  VARCHAR(50)  NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    payload         TEXT         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW(),
    published_at    TIMESTAMP,
    retry_count     INTEGER      NOT NULL DEFAULT 0,

    CONSTRAINT pk_outbox_events PRIMARY KEY (id),
    CONSTRAINT chk_outbox_status CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED')),
    CONSTRAINT chk_outbox_retry_count CHECK (retry_count >= 0)
);

-- Indexes for the outbox publisher query (most critical)
CREATE INDEX idx_outbox_status ON outbox_events (status);
CREATE INDEX idx_outbox_status_retry ON outbox_events (status, retry_count) WHERE status = 'PENDING';
CREATE INDEX idx_outbox_aggregate_id ON outbox_events (aggregate_id);
CREATE INDEX idx_outbox_aggregate_type ON outbox_events (aggregate_type);
CREATE INDEX idx_outbox_event_type ON outbox_events (event_type);
CREATE INDEX idx_outbox_created_at ON outbox_events (created_at);

-- Partial index for performance: only index PENDING events
CREATE INDEX idx_outbox_pending_events ON outbox_events (created_at, retry_count)
    WHERE status = 'PENDING';

COMMENT ON TABLE outbox_events IS 'Transactional outbox for guaranteed Kafka event delivery';
COMMENT ON COLUMN outbox_events.aggregate_id IS 'ID of the domain aggregate (e.g., accountId)';
COMMENT ON COLUMN outbox_events.aggregate_type IS 'Type of the aggregate (e.g., Account)';
COMMENT ON COLUMN outbox_events.event_type IS 'Type of domain event (e.g., ACCOUNT_OPENED)';
COMMENT ON COLUMN outbox_events.payload IS 'JSON serialized event payload';
COMMENT ON COLUMN outbox_events.retry_count IS 'Number of publication attempts (max 3)';
