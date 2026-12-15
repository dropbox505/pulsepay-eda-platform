CREATE TABLE IF NOT EXISTS verification_steps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    kyc_record_id UUID NOT NULL,
    step_type VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    result VARCHAR(1000),
    completed_at TIMESTAMP,
    CONSTRAINT fk_verification_steps_kyc_record
        FOREIGN KEY (kyc_record_id)
        REFERENCES kyc_records(id)
        ON DELETE CASCADE,
    CONSTRAINT chk_step_type CHECK (step_type IN ('DOCUMENT_CHECK', 'IDENTITY_VERIFICATION', 'ADDRESS_VERIFICATION', 'SANCTIONS_CHECK', 'PEP_CHECK')),
    CONSTRAINT chk_step_status CHECK (status IN ('PENDING', 'PASSED', 'FAILED', 'SKIPPED'))
);

CREATE INDEX idx_verification_steps_kyc_record_id ON verification_steps(kyc_record_id);
CREATE INDEX idx_verification_steps_step_type ON verification_steps(step_type);
CREATE INDEX idx_verification_steps_status ON verification_steps(status);
