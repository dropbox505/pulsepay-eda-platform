-- V2: Create accounts table
-- Stores bank account information linked to customers

CREATE TABLE accounts (
    id               UUID           NOT NULL DEFAULT gen_random_uuid(),
    account_id       VARCHAR(50)    NOT NULL,
    account_number   VARCHAR(20)    NOT NULL,
    customer_id      UUID           NOT NULL,
    account_type     VARCHAR(20)    NOT NULL,
    account_status   VARCHAR(20)    NOT NULL DEFAULT 'PENDING_KYC',
    balance          NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    currency         VARCHAR(3)     NOT NULL DEFAULT 'USD',
    interest_rate    NUMERIC(5, 4),
    overdraft_limit  NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    created_at       TIMESTAMP      NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP      NOT NULL DEFAULT NOW(),
    version          BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT pk_accounts PRIMARY KEY (id),
    CONSTRAINT uq_accounts_account_id UNIQUE (account_id),
    CONSTRAINT uq_accounts_account_number UNIQUE (account_number),
    CONSTRAINT fk_accounts_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE RESTRICT,
    CONSTRAINT chk_accounts_type CHECK (account_type IN ('SAVINGS', 'CHECKING', 'CURRENT')),
    CONSTRAINT chk_accounts_status CHECK (account_status IN ('PENDING_KYC', 'ACTIVE', 'SUSPENDED', 'CLOSED')),
    CONSTRAINT chk_accounts_balance CHECK (balance >= 0 OR overdraft_limit > 0),
    CONSTRAINT chk_accounts_interest_rate CHECK (interest_rate >= 0 AND interest_rate <= 1),
    CONSTRAINT chk_accounts_overdraft_limit CHECK (overdraft_limit >= 0),
    CONSTRAINT chk_accounts_currency CHECK (LENGTH(currency) = 3)
);

-- Indexes for frequent queries
CREATE INDEX idx_accounts_account_id ON accounts (account_id);
CREATE INDEX idx_accounts_account_number ON accounts (account_number);
CREATE INDEX idx_accounts_customer_id ON accounts (customer_id);
CREATE INDEX idx_accounts_status ON accounts (account_status);
CREATE INDEX idx_accounts_type ON accounts (account_type);
CREATE INDEX idx_accounts_customer_status ON accounts (customer_id, account_status);
CREATE INDEX idx_accounts_created_at ON accounts (created_at);

-- Trigger for auto-updating updated_at
CREATE TRIGGER trigger_accounts_updated_at
    BEFORE UPDATE ON accounts
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

COMMENT ON TABLE accounts IS 'Bank accounts linked to customers with balance and status tracking';
COMMENT ON COLUMN accounts.account_id IS 'Business account identifier (UUID as string)';
COMMENT ON COLUMN accounts.account_number IS 'Human-readable account number (e.g., ACC1234567890)';
COMMENT ON COLUMN accounts.account_status IS 'Current lifecycle status of the account';
COMMENT ON COLUMN accounts.version IS 'Optimistic locking version counter';
