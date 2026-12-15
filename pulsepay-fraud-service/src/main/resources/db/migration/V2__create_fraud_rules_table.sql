CREATE TABLE IF NOT EXISTS fraud_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_name VARCHAR(100) NOT NULL UNIQUE,
    rule_description VARCHAR(500),
    rule_weight NUMERIC(5,2) NOT NULL DEFAULT 0.0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rule_weight CHECK (rule_weight >= 0 AND rule_weight <= 100)
);

CREATE INDEX idx_fraud_rules_is_active ON fraud_rules(is_active);

CREATE TABLE IF NOT EXISTS fraud_risk_factors (
    fraud_record_id UUID NOT NULL,
    risk_factor VARCHAR(100) NOT NULL,
    CONSTRAINT fk_fraud_risk_factors_record
        FOREIGN KEY (fraud_record_id)
        REFERENCES fraud_records(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_fraud_risk_factors_record_id ON fraud_risk_factors(fraud_record_id);
