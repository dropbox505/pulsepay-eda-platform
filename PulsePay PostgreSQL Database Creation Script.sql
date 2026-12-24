-- PulsePay database setup for PostgreSQL (run with psql)
-- Requires CREATEDB privilege. Connect to a maintenance database such as postgres.
-- CREATE DATABASE does not support IF NOT EXISTS in PostgreSQL.
-- This psql script skips databases that already exist.

SELECT format('CREATE DATABASE %I ENCODING %L', dbname, 'UTF8')
FROM (VALUES
  ('pulsepay_account_db'),
  ('pulsepay_analytics_db'),
  ('pulsepay_audit_db'),
  ('pulsepay_kyc_db'),
  ('pulsepay_fraud_db'),
  ('pulsepay_notification_db'),
  ('pulsepay_transaction_db'),
  ('pulsepay_user_db')
) AS desired(dbname)
WHERE NOT EXISTS (
  SELECT 1 FROM pg_database WHERE datname = desired.dbname
)
\gexec

-- Verify PulsePay databases
SELECT datname AS database_name
FROM pg_database
WHERE datname LIKE 'pulsepay\_%' ESCAPE '\'
ORDER BY datname;
