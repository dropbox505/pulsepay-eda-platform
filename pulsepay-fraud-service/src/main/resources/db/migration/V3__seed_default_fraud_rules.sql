INSERT INTO fraud_rules (id, rule_name, rule_description, rule_weight, is_active, created_at)
VALUES
    (gen_random_uuid(), 'HIGH_INITIAL_DEPOSIT', 'Initial deposit exceeds $50,000 threshold', 20.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'TEMP_EMAIL_DOMAIN', 'Email address uses a known disposable/temporary email domain', 30.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'MULTIPLE_ACCOUNTS', 'Customer has opened multiple accounts', 15.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'HIGH_VELOCITY', 'High account creation velocity detected for customer', 10.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'GEO_RISK', 'Account originating from high-risk geographic region', 10.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'UNUSUAL_HOURS', 'Account created during unusual hours (2AM-5AM local time)', 5.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'DOCUMENT_MISMATCH', 'Identity document details do not match provided information', 25.0, TRUE, CURRENT_TIMESTAMP),
    (gen_random_uuid(), 'VPN_PROXY_USAGE', 'Connection via VPN or proxy service detected', 15.0, FALSE, CURRENT_TIMESTAMP)
ON CONFLICT (rule_name) DO NOTHING;
