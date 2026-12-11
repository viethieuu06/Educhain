CREATE TABLE chain_transactions (
    tx_id      VARCHAR(64) PRIMARY KEY,
    batch_id   UUID,
    tx_type    VARCHAR(20) NOT NULL,
    block_no   BIGINT      NOT NULL,
    status     VARCHAR(20) NOT NULL,
    ref_hash   VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_chain_tx_batch ON chain_transactions (batch_id);

CREATE TABLE merkle_proofs (
    sha256_hash VARCHAR(64) PRIMARY KEY,
    batch_id    UUID     NOT NULL,
    merkle_root VARCHAR(64) NOT NULL,
    proof_path  TEXT     NOT NULL
);

-- Chi dung cho che do LEDGER_MODE=local (so cai mo phong)
CREATE TABLE dev_ledger_state (
    state_key   VARCHAR(100) PRIMARY KEY,
    state_value TEXT NOT NULL
);
CREATE SEQUENCE dev_ledger_block_seq START 1;
