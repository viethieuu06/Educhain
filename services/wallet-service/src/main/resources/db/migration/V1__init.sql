CREATE TABLE share_links (
    id             UUID PRIMARY KEY,
    credential_id  UUID         NOT NULL,
    owner_username VARCHAR(100) NOT NULL,
    token_hash     VARCHAR(64)     NOT NULL UNIQUE,
    token_hint     VARCHAR(8)   NOT NULL,
    expires_at     TIMESTAMPTZ  NOT NULL,
    revoked        BOOLEAN      NOT NULL DEFAULT FALSE,
    access_count   INT          NOT NULL DEFAULT 0,
    last_access_at TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_share_owner ON share_links (owner_username);
