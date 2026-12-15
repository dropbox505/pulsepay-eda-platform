CREATE TABLE IF NOT EXISTS kyc_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    kyc_id VARCHAR(50) NOT NULL UNIQUE,
    account_id VARCHAR(100) NOT NULL UNIQUE,
    customer_id VARCHAR(100) NOT NULL,
    customer_name VARCHAR(255),
    email VARCHAR(255),
    kyc_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    risk_score INTEGER DEFAULT 0,
    document_type VARCHAR(50),
    document_number VARCHAR(100),
    document_image_url VARCHAR(500),
    rejection_reason VARCHAR(500),
    reviewed_by VARCHAR(255),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_kyc_status CHECK (kyc_status IN ('PENDING', 'IN_PROGRESS', 'APPROVED', 'REJECTED', 'MANUAL_REVIEW')),
    CONSTRAINT chk_risk_score CHECK (risk_score >= 0 AND risk_score <= 100)
);

CREATE INDEX idx_kyc_records_account_id ON kyc_records(account_id);
CREATE INDEX idx_kyc_records_customer_id ON kyc_records(customer_id);
CREATE INDEX idx_kyc_records_kyc_status ON kyc_records(kyc_status);
CREATE INDEX idx_kyc_records_created_at ON kyc_records(created_at);
