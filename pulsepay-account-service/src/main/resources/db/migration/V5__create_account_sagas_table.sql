-- V5: Create account_sagas table
-- Tracks the state of Account Opening Saga orchestrations

CREATE TABLE account_sagas (
    id                  UUID        NOT NULL DEFAULT gen_random_uuid(),
    saga_id             VARCHAR(100) NOT NULL,
    account_id          VARCHAR(50)  NOT NULL,
    saga_state          VARCHAR(30)  NOT NULL DEFAULT 'STARTED',
    compensation_data   TEXT,
    deadline_at         TIMESTAMP,
    retry_count         INTEGER NOT NULL DEFAULT 0,
    last_error          VARCHAR(1000),
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_account_sagas PRIMARY KEY (id),
    CONSTRAINT uq_account_sagas_saga_id UNIQUE (saga_id),
    CONSTRAINT chk_saga_state CHECK (saga_state IN (
        'STARTED',
        'KYC_PENDING',
        'KYC_COMPLETED',
        'FRAUD_PENDING',
        'FRAUD_CHECKED',
        'NOTIFICATION_SENT',
        'COMPLETED',
        'FAILED',
        'COMPENSATING',
        'COMPENSATED'
    ))
);

-- Indexes for saga lookup
CREATE INDEX idx_account_sagas_saga_id ON account_sagas (saga_id);
CREATE INDEX idx_account_sagas_account_id ON account_sagas (account_id);
CREATE INDEX idx_account_sagas_state ON account_sagas (saga_state);
CREATE INDEX idx_account_sagas_created_at ON account_sagas (created_at);

-- Trigger for auto-updating updated_at
CREATE TRIGGER trigger_account_sagas_updated_at
    BEFORE UPDATE ON account_sagas
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

COMMENT ON TABLE account_sagas IS 'Tracks Account Opening Saga state machine for distributed transaction coordination';
COMMENT ON COLUMN account_sagas.saga_id IS 'Unique saga instance identifier (SAGA-<UUID>)';
COMMENT ON COLUMN account_sagas.account_id IS 'The account being created by this saga';
COMMENT ON COLUMN account_sagas.saga_state IS 'Current state in the saga state machine';
COMMENT ON COLUMN account_sagas.compensation_data IS 'JSON data needed to perform compensation/rollback';
