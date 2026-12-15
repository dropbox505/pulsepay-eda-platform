-- V1: Create customers table
-- Stores customer profile and KYC information

CREATE TABLE customers (
    id              UUID            NOT NULL DEFAULT gen_random_uuid(),
    customer_id     VARCHAR(50)     NOT NULL,
    first_name      VARCHAR(100)    NOT NULL,
    last_name       VARCHAR(100)    NOT NULL,
    email           VARCHAR(255)    NOT NULL,
    phone           VARCHAR(20),
    date_of_birth   DATE,
    national_id     VARCHAR(50),
    address         VARCHAR(500),
    kyc_status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    version         BIGINT          NOT NULL DEFAULT 0,

    CONSTRAINT pk_customers PRIMARY KEY (id),
    CONSTRAINT uq_customers_customer_id UNIQUE (customer_id),
    CONSTRAINT uq_customers_email UNIQUE (email),
    CONSTRAINT uq_customers_national_id UNIQUE (national_id),
    CONSTRAINT chk_customers_kyc_status CHECK (kyc_status IN ('PENDING', 'APPROVED', 'REJECTED', 'UNDER_REVIEW'))
);

-- Indexes for frequent queries
CREATE INDEX idx_customers_customer_id ON customers (customer_id);
CREATE INDEX idx_customers_email ON customers (email);
CREATE INDEX idx_customers_national_id ON customers (national_id);
CREATE INDEX idx_customers_kyc_status ON customers (kyc_status);
CREATE INDEX idx_customers_phone ON customers (phone);

-- Trigger for auto-updating updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER trigger_customers_updated_at
    BEFORE UPDATE ON customers
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

COMMENT ON TABLE customers IS 'Stores customer profile and KYC information for the banking platform';
COMMENT ON COLUMN customers.customer_id IS 'Business customer identifier (e.g., CUST12345ABCDE)';
COMMENT ON COLUMN customers.kyc_status IS 'Know Your Customer verification status';
COMMENT ON COLUMN customers.version IS 'Optimistic locking version counter';
