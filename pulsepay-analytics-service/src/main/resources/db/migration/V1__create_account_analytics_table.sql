CREATE TABLE account_analytics (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    analytics_id VARCHAR(255) NOT NULL UNIQUE,
    date DATE NOT NULL UNIQUE,
    total_accounts_opened BIGINT DEFAULT 0,
    total_accounts_approved BIGINT DEFAULT 0,
    total_accounts_rejected BIGINT DEFAULT 0,
    total_deposit_amount NUMERIC(19,4) DEFAULT 0,
    average_deposit_amount NUMERIC(19,4),
    total_kyc_approved BIGINT DEFAULT 0,
    total_kyc_rejected BIGINT DEFAULT 0,
    total_fraud_detected BIGINT DEFAULT 0,
    average_kyc_risk_score DOUBLE PRECISION,
    average_fraud_score DOUBLE PRECISION,
    accounts_by_type TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_account_analytics_date ON account_analytics(date);
