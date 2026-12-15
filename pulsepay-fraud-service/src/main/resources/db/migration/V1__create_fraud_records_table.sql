CREATE TABLE IF NOT EXISTS fraud_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fraud_id VARCHAR(50) NOT NULL UNIQUE,
    account_id VARCHAR(100) NOT NULL UNIQUE,
    customer_id VARCHAR(100),
    fraud_score NUMERIC(5,2) DEFAULT 0.0,
    fraud_status VARCHAR(20) NOT NULL DEFAULT 'CLEAN',
    ip_address VARCHAR(50),
    device_fingerprint VARCHAR(255),
    geo_location VARCHAR(100),
    evaluation_details TEXT,
    initial_deposit NUMERIC(15,2),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_fraud_status CHECK (fraud_status IN ('CLEAN', 'SUSPICIOUS', 'FRAUDULENT')),
    CONSTRAINT chk_fraud_score CHECK (fraud_score >= 0 AND fraud_score <= 100)
);

CREATE INDEX idx_fraud_records_account_id ON fraud_records(account_id);
CREATE INDEX idx_fraud_records_customer_id ON fraud_records(customer_id);
CREATE INDEX idx_fraud_records_fraud_status ON fraud_records(fraud_status);
CREATE INDEX idx_fraud_records_created_at ON fraud_records(created_at);
