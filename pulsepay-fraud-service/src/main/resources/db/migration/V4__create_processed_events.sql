CREATE TABLE processed_events (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    consumer     VARCHAR(100) NOT NULL,
    event_id     VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_processed_event_consumer UNIQUE (consumer, event_id)
);

CREATE INDEX idx_processed_events_event_id ON processed_events(event_id);
