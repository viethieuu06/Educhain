package vn.edu.actvn.educhain.blockchain.ledger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * So cai mo phong luu trong PostgreSQL de chay thu khong can mang Fabric.
 * Ap dung dung cac quy tac cua chaincode CredentialRegistry: BR05 (khong ghi trung hash),
 * BR06 (chi to chuc phat hanh duoc thu hoi), BR08 (thu hoi khong hoan tac).
 * KHONG dung che do nay cho moi truong that: no khong co tinh bat bien cua blockchain.
 */
@Component
@ConditionalOnProperty(name = "educhain.ledger.mode", havingValue = "local", matchIfMissing = true)
public class LocalLedgerAdapter implements LedgerAdapter {
    private final LedgerStateRepository state;
    private final ObjectMapper json;

    public LocalLedgerAdapter(LedgerStateRepository state, ObjectMapper json) {
        this.state = state;
        this.json = json;
    }

    @Override
    public String mode() { return "local"; }

    @Override
    @Transactional
    public synchronized TxResult anchorBatch(String batchId, String merkleRoot, String issuerMsp, int totalCount, List<String> hashes) {
        if (state.existsById("BATCH_" + batchId)) throw new LedgerException(LedgerException.Kind.ALREADY_EXISTS, "batch " + batchId + " already anchored");
        String now = Instant.now().toString();
        put("BATCH_" + batchId, new BatchRecord(merkleRoot, issuerMsp, totalCount, now));
        writeHashes(batchId, issuerMsp, hashes, now);
        return tx();
    }

    @Override
    @Transactional
    public synchronized TxResult appendHashes(String batchId, String issuerMsp, List<String> hashes) {
        BatchRecord b = queryBatch(batchId).orElseThrow(() -> new LedgerException(LedgerException.Kind.NOT_FOUND, "batch " + batchId));
        if (!b.issuerMsp().equals(issuerMsp)) throw new LedgerException(LedgerException.Kind.FORBIDDEN, "only issuer can append");
        writeHashes(batchId, issuerMsp, hashes, Instant.now().toString());
        return tx();
    }

    private void writeHashes(String batchId, String msp, List<String> hashes, String now) {
        for (String h : hashes) {
            if (state.existsById("CRED_" + h)) {                       // BR05
                throw new LedgerException(LedgerException.Kind.ALREADY_EXISTS, "hash " + h + " already anchored");
            }
        }
        for (String h : hashes) put("CRED_" + h, new LedgerRecord(batchId, msp, "ISSUED", now, null, null, null));
    }

    @Override
    @Transactional
    public synchronized TxResult revoke(String hash, String reasonCode, String callerMsp) {
        LedgerRecord r = queryRecord(hash).orElseThrow(() -> new LedgerException(LedgerException.Kind.NOT_FOUND, "hash " + hash));
        if (!r.issuerMsp().equals(callerMsp)) {                        // BR06
            throw new LedgerException(LedgerException.Kind.FORBIDDEN, "only issuer " + r.issuerMsp() + " can revoke");
        }
        if (!"ISSUED".equals(r.status())) {                             // BR08
            throw new LedgerException(LedgerException.Kind.INVALID_STATE, "credential is " + r.status());
        }
        put("CRED_" + hash, new LedgerRecord(r.batchId(), r.issuerMsp(), "REVOKED", r.issuedAt(), Instant.now().toString(), reasonCode, null));
        return tx();
    }

    @Override
    @Transactional
    public synchronized TxResult replace(String oldHash, String newHash, String callerMsp) {
        LedgerRecord r = queryRecord(oldHash).orElseThrow(() -> new LedgerException(LedgerException.Kind.NOT_FOUND, "hash " + oldHash));
        LedgerRecord n = queryRecord(newHash).orElseThrow(() -> new LedgerException(LedgerException.Kind.NOT_FOUND, "hash " + newHash));
        if (!r.issuerMsp().equals(callerMsp) || !n.issuerMsp().equals(callerMsp)) {
            throw new LedgerException(LedgerException.Kind.FORBIDDEN, "replace not allowed");
        }
        if (!"ISSUED".equals(r.status())) throw new LedgerException(LedgerException.Kind.INVALID_STATE, "credential is " + r.status());
        put("CRED_" + oldHash, new LedgerRecord(r.batchId(), r.issuerMsp(), "REPLACED", r.issuedAt(), null, null, newHash));
        return tx();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<LedgerRecord> queryRecord(String hash) {
        return state.findById("CRED_" + hash).map(s -> read(s.getValue(), LedgerRecord.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BatchRecord> queryBatch(String batchId) {
        return state.findById("BATCH_" + batchId).map(s -> read(s.getValue(), BatchRecord.class));
    }

    private TxResult tx() {
        return new TxResult(Hashing.sha256Hex(UUID.randomUUID().toString()), state.nextBlock());
    }

    private void put(String key, Object value) {
        try {
            String v = json.writeValueAsString(value);
            state.findById(key).ifPresentOrElse(s -> s.setValue(v), () -> state.save(new LedgerState(key, v)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> T read(String v, Class<T> type) {
        try {
            return json.readValue(v, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
