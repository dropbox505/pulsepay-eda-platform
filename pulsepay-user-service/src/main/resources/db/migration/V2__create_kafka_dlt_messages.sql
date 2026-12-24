CREATE TABLE IF NOT EXISTS kafka_dlt_messages (
    id                  UUID          PRIMARY KEY,
    event_id            VARCHAR(128)  NOT NULL,
    original_topic      VARCHAR(255)  NOT NULL,
    dlt_topic           VARCHAR(255)  NOT NULL,
    message_key         VARCHAR(255),
    payload             TEXT          NOT NULL,
    headers             JSONB,
    error_message       TEXT,
    retry_count         INTEGER       NOT NULL DEFAULT 0,
    max_retries         INTEGER       NOT NULL,
    status              VARCHAR(20)   NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    last_retry_at       TIMESTAMPTZ,
    next_retry_at       TIMESTAMPTZ,
    resolved_at         TIMESTAMPTZ,
    original_partition  INTEGER,
    original_offset     BIGINT,
    CONSTRAINT uq_kafka_dlt_event_topic UNIQUE (event_id, dlt_topic),
    CONSTRAINT ck_kafka_dlt_status CHECK (
        status IN ('PENDING', 'RETRYING', 'REPUBLISHED', 'RESOLVED', 'EXHAUSTED')
    ),
    CONSTRAINT ck_kafka_dlt_retry_count CHECK (retry_count >= 0)
);

CREATE INDEX IF NOT EXISTS idx_kafka_dlt_retry
    ON kafka_dlt_messages(status, next_retry_at);

CREATE INDEX IF NOT EXISTS idx_kafka_dlt_original_topic
    ON kafka_dlt_messages(original_topic);

CREATE INDEX IF NOT EXISTS idx_kafka_dlt_created_at
    ON kafka_dlt_messages(created_at);
