CREATE INDEX IF NOT EXISTS idx_accounts_status_created_at
    ON accounts(account_status, created_at);

CREATE INDEX IF NOT EXISTS idx_transactions_account_status_created
    ON accounts(account_id, account_status, created_at);

CREATE INDEX IF NOT EXISTS idx_outbox_pending_retry_created
    ON outbox_events(status, retry_count, created_at)
    WHERE status = 'PENDING';

CREATE INDEX IF NOT EXISTS idx_sagas_state_deadline
    ON account_sagas(saga_state, deadline_at)
    WHERE saga_state IN ('STARTED', 'KYC_PENDING', 'FRAUD_PENDING', 'COMPENSATING');
