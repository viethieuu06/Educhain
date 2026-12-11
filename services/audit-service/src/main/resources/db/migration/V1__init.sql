-- Nhat ky chi-ghi-them; moi ban ghi mang bam cua ban ghi truoc (chuoi bam) de phat hien sua/xoa.
CREATE TABLE audit_logs (
    id               BIGSERIAL PRIMARY KEY,
    topic            VARCHAR(60)  NOT NULL,
    service          VARCHAR(40),
    action           VARCHAR(60)  NOT NULL,
    actor            VARCHAR(100),
    institution_code VARCHAR(20),
    object_type      VARCHAR(30),
    object_id        VARCHAR(100),
    detail           TEXT,
    payload          TEXT         NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL,
    prev_hash        VARCHAR(64)     NOT NULL,
    entry_hash       VARCHAR(64)     NOT NULL
);
CREATE INDEX idx_audit_created ON audit_logs (created_at DESC);
CREATE INDEX idx_audit_inst ON audit_logs (institution_code, created_at DESC);

CREATE FUNCTION audit_logs_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_no_update BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION audit_logs_immutable();
