CREATE TABLE notifications (
    id         UUID PRIMARY KEY,
    event_id   UUID         NOT NULL UNIQUE,
    recipient  VARCHAR(150) NOT NULL,
    subject    VARCHAR(200) NOT NULL,
    body       TEXT         NOT NULL,
    status     VARCHAR(10)  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    last_error TEXT,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sent_at    TIMESTAMPTZ
);
CREATE INDEX idx_notifications_pending ON notifications (status, created_at);
