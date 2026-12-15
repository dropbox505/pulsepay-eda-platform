-- V4: Create otp_verifications table
-- Stores OTP verification records for authentication

CREATE TABLE otp_verifications (
    id          UUID        NOT NULL DEFAULT gen_random_uuid(),
    phone       VARCHAR(20),
    email       VARCHAR(255),
    otp_code    VARCHAR(255) NOT NULL,
    purpose     VARCHAR(30)  NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    attempts    INTEGER      NOT NULL DEFAULT 0,
    expires_at  TIMESTAMP    NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_otp_verifications PRIMARY KEY (id),
    CONSTRAINT chk_otp_purpose CHECK (purpose IN ('LOGIN', 'ACCOUNT_OPENING', 'TRANSACTION', 'PASSWORD_RESET')),
    CONSTRAINT chk_otp_status CHECK (status IN ('PENDING', 'VERIFIED', 'EXPIRED', 'INVALIDATED')),
    CONSTRAINT chk_otp_attempts CHECK (attempts >= 0),
    CONSTRAINT chk_otp_identifier CHECK (phone IS NOT NULL OR email IS NOT NULL)
);

-- Indexes for OTP lookup queries
CREATE INDEX idx_otp_phone ON otp_verifications (phone) WHERE phone IS NOT NULL;
CREATE INDEX idx_otp_email ON otp_verifications (email) WHERE email IS NOT NULL;
CREATE INDEX idx_otp_status ON otp_verifications (status);
CREATE INDEX idx_otp_expires_at ON otp_verifications (expires_at);
CREATE INDEX idx_otp_phone_purpose_status ON otp_verifications (phone, purpose, status)
    WHERE phone IS NOT NULL AND status = 'PENDING';
CREATE INDEX idx_otp_email_purpose_status ON otp_verifications (email, purpose, status)
    WHERE email IS NOT NULL AND status = 'PENDING';
CREATE INDEX idx_otp_created_at ON otp_verifications (created_at);

COMMENT ON TABLE otp_verifications IS 'OTP verification records for customer authentication';
COMMENT ON COLUMN otp_verifications.otp_code IS 'BCrypt hashed OTP code for security';
COMMENT ON COLUMN otp_verifications.purpose IS 'Purpose for which OTP was generated';
COMMENT ON COLUMN otp_verifications.attempts IS 'Number of verification attempts (max 3)';
COMMENT ON COLUMN otp_verifications.expires_at IS 'OTP expiration time (5 minutes from creation)';
