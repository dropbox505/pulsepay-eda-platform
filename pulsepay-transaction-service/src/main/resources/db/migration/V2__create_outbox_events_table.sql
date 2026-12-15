CREATE TABLE IF NOT EXISTS outbox_events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_id    VARCHAR(255) NOT NULL,
    aggregate_type  VARCHAR(100) NOT NULL DEFAULT 'TRANSACTION',
    event_type      VARCHAR(255) NOT NULL,
    payload         TEXT NOT NULL,
    published       BOOLEAN NOT NULL DEFAULT FALSE,
    retry_count     INTEGER NOT NULL DEFAULT 0,
    error_message   TEXT,
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    published_at    TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_outbox_published     ON outbox_events (published);
CREATE INDEX idx_outbox_aggregate_id  ON outbox_events (aggregate_id);
CREATE INDEX idx_outbox_created_at    ON outbox_events (created_at);
