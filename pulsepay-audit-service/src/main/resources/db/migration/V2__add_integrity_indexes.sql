CREATE INDEX IF NOT EXISTS idx_audit_logs_event_created
    ON audit_logs(event_type, created_at);

CREATE INDEX IF NOT EXISTS idx_audit_logs_aggregate_created
    ON audit_logs(aggregate_type, aggregate_id, created_at);

CREATE INDEX IF NOT EXISTS idx_audit_logs_correlation_created
    ON audit_logs(correlation_id, created_at);
