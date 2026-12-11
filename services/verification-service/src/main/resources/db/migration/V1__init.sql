CREATE TABLE api_clients (
    id            UUID PRIMARY KEY,
    name          VARCHAR(150) NOT NULL,
    contact_email VARCHAR(150),
    key_prefix    VARCHAR(12)  NOT NULL,
    key_hash      VARCHAR(64)     NOT NULL UNIQUE,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    daily_limit   INT          NOT NULL DEFAULT 1000,
    used_today    INT          NOT NULL DEFAULT 0,
    usage_date    DATE,
    created_by    VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE verification_logs (
    id               BIGSERIAL PRIMARY KEY,
    channel          VARCHAR(10) NOT NULL,
    result           VARCHAR(20) NOT NULL,
    credential_id    UUID,
    institution_code VARCHAR(20),
    api_client_id    UUID,
    client_ip_hash   VARCHAR(64),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_vlogs_created ON verification_logs (created_at);
