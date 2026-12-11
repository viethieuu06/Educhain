-- credential_db (Hinh 5.13 trong bao cao)
CREATE TABLE degree_templates (
    id               UUID PRIMARY KEY,
    institution_code VARCHAR(20)  NOT NULL,
    code             VARCHAR(30)  NOT NULL,
    name             VARCHAR(200) NOT NULL,
    degree_title     VARCHAR(100) NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (institution_code, code)
);

CREATE TABLE issuance_batches (
    id                     UUID PRIMARY KEY,
    institution_code       VARCHAR(20)  NOT NULL,
    template_id            UUID         NOT NULL REFERENCES degree_templates (id),
    decision_no            VARCHAR(50)  NOT NULL,
    decision_date          DATE         NOT NULL,
    status                 VARCHAR(20)  NOT NULL,
    total                  INT          NOT NULL DEFAULT 0,
    signed_count           INT          NOT NULL DEFAULT 0,
    created_by             VARCHAR(100) NOT NULL,
    submitted_at           TIMESTAMPTZ,
    approved_by            VARCHAR(100),
    approved_at            TIMESTAMPTZ,
    reject_reason          TEXT,
    issued_by              VARCHAR(100),
    merkle_root            VARCHAR(64),
    tx_ids                 TEXT,
    block_no               BIGINT,
    failure_reason         TEXT,
    issued_at              TIMESTAMPTZ,
    replaces_credential_id UUID,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_batches_inst_status ON issuance_batches (institution_code, status);

CREATE TABLE holders (
    id               UUID PRIMARY KEY,
    institution_code VARCHAR(20)  NOT NULL,
    student_code     VARCHAR(30)  NOT NULL,
    full_name        VARCHAR(150) NOT NULL,
    date_of_birth    DATE         NOT NULL,
    email            VARCHAR(150),
    UNIQUE (institution_code, student_code)
);

CREATE TABLE credentials (
    id               UUID PRIMARY KEY,
    batch_id         UUID         NOT NULL REFERENCES issuance_batches (id),
    holder_id        UUID         NOT NULL REFERENCES holders (id),
    institution_code VARCHAR(20)  NOT NULL,
    full_name        VARCHAR(150) NOT NULL,
    date_of_birth    DATE         NOT NULL,
    major            VARCHAR(150) NOT NULL,
    classification   VARCHAR(30)  NOT NULL,
    graduation_year  INT          NOT NULL,
    serial_no        VARCHAR(30)  NOT NULL,
    registry_no      VARCHAR(30)  NOT NULL,
    verify_code      VARCHAR(12)     NOT NULL UNIQUE,
    file_id          VARCHAR(60),
    sha256_hash      VARCHAR(64) UNIQUE,
    status           VARCHAR(20)  NOT NULL,
    tx_id            VARCHAR(64),
    issued_at        TIMESTAMPTZ,
    replaces_id      UUID REFERENCES credentials (id),
    replaced_by_id   UUID REFERENCES credentials (id),
    revoked_at       TIMESTAMPTZ,
    revoke_reason    VARCHAR(30),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (institution_code, serial_no)
);
CREATE INDEX idx_credentials_batch ON credentials (batch_id);
CREATE INDEX idx_credentials_holder ON credentials (holder_id);

CREATE TABLE revocation_requests (
    id            UUID PRIMARY KEY,
    credential_id UUID         NOT NULL REFERENCES credentials (id),
    reason_code   VARCHAR(30)  NOT NULL,
    reason_text   TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    requested_by  VARCHAR(100) NOT NULL,
    decided_by    VARCHAR(100),
    decided_at    TIMESTAMPTZ,
    reject_reason TEXT,
    tx_id         VARCHAR(64),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE correction_requests (
    id              UUID PRIMARY KEY,
    credential_id   UUID         NOT NULL REFERENCES credentials (id),
    requested_by    VARCHAR(100) NOT NULL,
    field_name      VARCHAR(30)  NOT NULL,
    current_value   TEXT,
    requested_value TEXT         NOT NULL,
    explanation     TEXT         NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    handled_by      VARCHAR(100),
    handled_at      TIMESTAMPTZ,
    note            TEXT,
    new_batch_id    UUID,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Transactional Outbox (muc 5.3.3)
CREATE TABLE outbox_events (
    id           BIGSERIAL PRIMARY KEY,
    topic        VARCHAR(60)  NOT NULL,
    msg_key      VARCHAR(100),
    event_type   VARCHAR(200) NOT NULL,
    payload      TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX idx_outbox_pending ON outbox_events (id) WHERE published_at IS NULL;

CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Mau van bang mac dinh cho co so dao tao mau HVM
INSERT INTO degree_templates (id, institution_code, code, name, degree_title)
VALUES ('6f1c6a52-3f7e-4d39-9b51-0d0a3c1e0001', 'HVM', 'KS', 'Bằng kỹ sư (chính quy)', 'BẰNG KỸ SƯ'),
       ('6f1c6a52-3f7e-4d39-9b51-0d0a3c1e0002', 'HVM', 'CN', 'Bằng cử nhân (chính quy)', 'BẰNG CỬ NHÂN');
