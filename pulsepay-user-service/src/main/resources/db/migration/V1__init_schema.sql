CREATE TABLE IF NOT EXISTS users (
    id                  VARCHAR(36)   PRIMARY KEY,
    first_name          VARCHAR(100)  NOT NULL,
    last_name           VARCHAR(100)  NOT NULL,
    email               VARCHAR(255)  NOT NULL UNIQUE,
    phone_number        VARCHAR(20)   NOT NULL UNIQUE,
    password_hash       VARCHAR(255)  NOT NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'PENDING_VERIFICATION',
    email_verified      BOOLEAN       NOT NULL DEFAULT FALSE,
    phone_verified      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    last_login_at       TIMESTAMPTZ
);

CREATE INDEX idx_users_email        ON users(email);
CREATE INDEX idx_users_phone_number ON users(phone_number);
CREATE INDEX idx_users_status       ON users(status);

CREATE TABLE IF NOT EXISTS refresh_tokens (
    id          VARCHAR(36)   PRIMARY KEY,
    token       VARCHAR(512)  NOT NULL UNIQUE,
    user_id     VARCHAR(36)   NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at  TIMESTAMPTZ   NOT NULL,
    revoked     BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_token   ON refresh_tokens(token);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id          VARCHAR(36)   PRIMARY KEY,
    token       VARCHAR(512)  NOT NULL UNIQUE,
    user_id     VARCHAR(36)   NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at  TIMESTAMPTZ   NOT NULL,
    used        BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_password_reset_tokens_token   ON password_reset_tokens(token);
CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens(user_id);
