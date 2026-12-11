CREATE TABLE institutions (
    id                     UUID PRIMARY KEY,
    code                   VARCHAR(20)  NOT NULL UNIQUE,
    name                   VARCHAR(200) NOT NULL,
    msp_id                 VARCHAR(50) UNIQUE,
    representative         VARCHAR(100),
    contact_email          VARCHAR(100),
    establishment_decision VARCHAR(100),
    status                 VARCHAR(20)  NOT NULL,
    review_note            TEXT,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE institution_keys (
    id              UUID PRIMARY KEY,
    institution_id  UUID NOT NULL REFERENCES institutions (id),
    certificate_pem TEXT NOT NULL,
    valid_from      DATE NOT NULL,
    valid_to        DATE
);
