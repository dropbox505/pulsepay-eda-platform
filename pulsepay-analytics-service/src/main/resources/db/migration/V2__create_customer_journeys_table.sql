CREATE TABLE customer_journeys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journey_id VARCHAR(255) NOT NULL UNIQUE,
    account_id VARCHAR(255) NOT NULL UNIQUE,
    customer_id VARCHAR(255),
    journey_started TIMESTAMP,
    account_created TIMESTAMP,
    kyc_initiated TIMESTAMP,
    kyc_completed TIMESTAMP,
    fraud_checked TIMESTAMP,
    notification_sent TIMESTAMP,
    journey_completed TIMESTAMP,
    total_duration_ms BIGINT,
    final_status VARCHAR(20),
    kyc_status VARCHAR(50),
    fraud_status VARCHAR(50),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_customer_journeys_account_id ON customer_journeys(account_id);
CREATE INDEX idx_customer_journeys_customer_id ON customer_journeys(customer_id);
CREATE INDEX idx_customer_journeys_final_status ON customer_journeys(final_status);
