CREATE TABLE users (
    id                   UUID PRIMARY KEY,
    username             VARCHAR(50)  NOT NULL UNIQUE,
    password_hash        VARCHAR(255) NOT NULL,
    full_name            VARCHAR(100) NOT NULL,
    email                VARCHAR(100),
    institution_code     VARCHAR(20),
    status               VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    failed_attempts      INT          NOT NULL DEFAULT 0,
    locked_until         TIMESTAMPTZ,
    totp_secret          VARCHAR(64),
    must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_roles (
    user_id UUID        NOT NULL REFERENCES users (id),
    role    VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, role)
);
CREATE INDEX idx_users_institution ON users (institution_code);
