CREATE TABLE IF NOT EXISTS transactions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key     UUID NOT NULL,
    source_account_id   UUID NOT NULL,
    target_account_id   UUID,
    source_account_number VARCHAR(50) NOT NULL,
    target_account_number VARCHAR(50),
    amount              DECIMAL(15, 2) NOT NULL,
    currency            VARCHAR(3) NOT NULL DEFAULT 'INR',
    type                VARCHAR(30) NOT NULL,
    status              VARCHAR(30) NOT NULL,
    reference_number    VARCHAR(50) UNIQUE,
    description         VARCHAR(500),
    failure_reason      VARCHAR(1000),
    channel             VARCHAR(30),
    scheduled_at        TIMESTAMP WITH TIME ZONE,
    bulk_transaction_id UUID,
    initiated_at        TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    processed_at        TIMESTAMP WITH TIME ZONE,
    completed_at        TIMESTAMP WITH TIME ZONE,
    retry_count         INTEGER NOT NULL DEFAULT 0,
    metadata            TEXT,
    correlation_id      UUID,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE UNIQUE INDEX idx_transactions_idempotency_key ON transactions (idempotency_key);
CREATE UNIQUE INDEX idx_transactions_reference_number ON transactions (reference_number);
CREATE INDEX idx_transactions_source_account_id    ON transactions (source_account_id);
CREATE INDEX idx_transactions_target_account_id    ON transactions (target_account_id);
CREATE INDEX idx_transactions_status               ON transactions (status);
CREATE INDEX idx_transactions_type                 ON transactions (type);
CREATE INDEX idx_transactions_bulk_transaction_id  ON transactions (bulk_transaction_id);
