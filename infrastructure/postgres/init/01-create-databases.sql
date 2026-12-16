-- PulsePay EDA Platform — PostgreSQL initialization
-- Creates one database per microservice (run once on first container start)

CREATE DATABASE pulsepay_user_db         WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_account_db      WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_kyc_db          WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_notification_db WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_fraud_db        WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_audit_db        WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_analytics_db    WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;
CREATE DATABASE pulsepay_transaction_db  WITH OWNER pulsepay_user ENCODING 'UTF8' LC_COLLATE 'en_US.utf8' LC_CTYPE 'en_US.utf8' TEMPLATE template0;

GRANT ALL PRIVILEGES ON DATABASE pulsepay_user_db         TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_account_db      TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_kyc_db          TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_notification_db TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_fraud_db        TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_audit_db        TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_analytics_db    TO pulsepay_user;
GRANT ALL PRIVILEGES ON DATABASE pulsepay_transaction_db  TO pulsepay_user;
