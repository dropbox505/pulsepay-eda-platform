-- Audit logs table — IMMUTABLE. Rows are only ever INSERTed, never UPDATEd or DELETEd.
CREATE TABLE audit_logs (
    id               UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    audit_id         VARCHAR(255) NOT NULL UNIQUE,
    event_type       VARCHAR(100) NOT NULL,
    aggregate_type   VARCHAR(50),
    aggregate_id     VARCHAR(255),
    action           VARCHAR(50),
    actor_id         VARCHAR(255),
    actor_type       VARCHAR(50),
    old_value        TEXT,
    new_value        TEXT,
    ip_address       VARCHAR(45),
    correlation_id   VARCHAR(255),
    kafka_topic      VARCHAR(255),
    kafka_partition  INTEGER,
    kafka_offset     BIGINT,
    event_timestamp  TIMESTAMP    NOT NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    checksum         VARCHAR(64)
);

CREATE INDEX idx_audit_logs_aggregate_id   ON audit_logs(aggregate_id);
CREATE INDEX idx_audit_logs_event_type     ON audit_logs(event_type);
CREATE INDEX idx_audit_logs_created_at     ON audit_logs(created_at);
CREATE INDEX idx_audit_logs_correlation_id ON audit_logs(correlation_id);
