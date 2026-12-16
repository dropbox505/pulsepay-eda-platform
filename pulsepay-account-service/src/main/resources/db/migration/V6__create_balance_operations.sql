CREATE TABLE balance_operations (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_key       VARCHAR(100) NOT NULL,
    account_id          UUID NOT NULL,
    operation_type      VARCHAR(10) NOT NULL,
    amount              NUMERIC(19, 2) NOT NULL,
    currency            VARCHAR(3) NOT NULL,
    transaction_reference VARCHAR(100) NOT NULL,
    created_at          TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_balance_operation_key UNIQUE (operation_key),
    CONSTRAINT fk_balance_operation_account FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
    CONSTRAINT chk_balance_operation_type CHECK (operation_type IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_balance_operation_amount CHECK (amount > 0)
);

CREATE INDEX idx_balance_operations_account_id ON balance_operations(account_id);
CREATE INDEX idx_balance_operations_transaction_reference
    ON balance_operations(transaction_reference);
