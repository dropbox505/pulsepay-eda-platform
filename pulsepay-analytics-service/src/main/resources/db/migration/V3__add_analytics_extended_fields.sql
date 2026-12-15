-- V3: Extend account_analytics with counters for the 24 newly added Kafka topics
-- (customer, KYC detail, fraud detail, notification results, auth, saga)

ALTER TABLE account_analytics
  ADD COLUMN IF NOT EXISTS total_customers_registered    BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_logins                  BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_logins_failed           BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_kyc_initiated           BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_manual_reviews          BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_fraud_alerts_raised     BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_fraud_cases_created     BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_notifications_sent      BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_notifications_delivered BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_notifications_failed    BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS total_suspicious_activities   BIGINT           DEFAULT 0,
  ADD COLUMN IF NOT EXISTS average_account_opening_time_ms DOUBLE PRECISION DEFAULT 0.0,
  ADD COLUMN IF NOT EXISTS notification_delivery_rate    DOUBLE PRECISION DEFAULT 0.0,
  ADD COLUMN IF NOT EXISTS login_success_rate            DOUBLE PRECISION DEFAULT 0.0;
