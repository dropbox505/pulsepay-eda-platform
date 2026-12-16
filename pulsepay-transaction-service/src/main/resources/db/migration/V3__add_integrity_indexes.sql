CREATE INDEX IF NOT EXISTS idx_transactions_source_status_created
    ON transactions(source_account_id, status, created_at);

CREATE INDEX IF NOT EXISTS idx_transactions_target_status_created
    ON transactions(target_account_id, status, created_at);

CREATE INDEX IF NOT EXISTS idx_transactions_status_scheduled
    ON transactions(status, scheduled_at)
    WHERE scheduled_at IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_outbox_pending_created
    ON outbox_events(published, retry_count, created_at)
    WHERE published = FALSE;
