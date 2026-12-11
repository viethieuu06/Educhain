package vn.edu.actvn.educhain.blockchain;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.actvn.educhain.blockchain.ledger.LedgerAdapter;
import vn.edu.actvn.educhain.blockchain.ledger.LedgerException;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Nhan credential.signed, tinh cay Merkle, ghi so cai theo lo <= 200 hash moi giao dich,
 * thu lai toi da 5 lan voi loi tam thoi, phat chain.anchored hoac chain.failed (muc 5.3.3).
 * Consumer luy dang: dot da ghi thi chi phat lai su kien.
 */
@Service
public class AnchorService {
    private static final Logger log = LoggerFactory.getLogger(AnchorService.class);
    private final LedgerAdapter ledger;
    private final ChainTransactionRepository txs;
    private final MerkleProofRepository proofs;
    private final KafkaTemplate<String, Object> kafka;
    private final ObjectMapper json;
    private final TransactionTemplate tx;
    private final int chunkSize;
    private final int maxAttempts;
    private final long backoffMs;

    public AnchorService(LedgerAdapter ledger, ChainTransactionRepository txs, MerkleProofRepository proofs,
                         KafkaTemplate<String, Object> kafka, ObjectMapper json, TransactionTemplate tx,
                         @Value("${educhain.ledger.chunk-size:200}") int chunkSize,
                         @Value("${educhain.ledger.max-attempts:5}") int maxAttempts,
                         @Value("${educhain.ledger.backoff-ms:1000}") long backoffMs) {
        this.ledger = ledger;
        this.txs = txs;
        this.proofs = proofs;
        this.kafka = kafka;
        this.json = json;
        this.tx = tx;
        this.chunkSize = chunkSize;
        this.maxAttempts = maxAttempts;
        this.backoffMs = backoffMs;
    }

    @KafkaListener(topics = Topics.CREDENTIAL_SIGNED)
    public void onSigned(Events.CredentialSigned e) {
        String batchId = e.batchId().toString();
        try {
            List<ChainTransaction> done = txs.findByBatchIdAndTxTypeInOrderByBlockNo(e.batchId(), List.of("ANCHOR", "APPEND"));
            var existing = ledger.queryBatch(batchId);
            if (existing.isPresent() && !done.isEmpty() && done.size() == chunks(e.hashes()).size()) {
                publishAnchored(e.batchId(), existing.get().merkleRoot(), done);   // su kien lap lai
                return;
            }
            MerkleTree tree = new MerkleTree(e.hashes());
            String root = tree.root();
            saveProofs(e.batchId(), tree, e.hashes());

            List<List<String>> parts = chunks(e.hashes());
            List<ChainTransaction> written = new ArrayList<>(done);
            for (int i = done.size(); i < parts.size(); i++) {
                List<String> part = parts.get(i);
                final boolean first = i == 0;
                LedgerAdapter.TxResult r = withRetry(() -> first
                        ? ledger.anchorBatch(batchId, root, e.issuerMsp(), e.hashes().size(), part)
                        : ledger.appendHashes(batchId, e.issuerMsp(), part), batchId);
                ChainTransaction ct = new ChainTransaction(r.txId(), e.batchId(), first ? "ANCHOR" : "APPEND", r.blockNumber(), null);
                tx.executeWithoutResult(s -> txs.save(ct));
                written.add(ct);
            }
            publishAnchored(e.batchId(), root, written);
        } catch (LedgerException ex) {
            log.error("Ghi so cai that bai cho dot {}: {}", batchId, ex.getMessage());
            kafka.send(Topics.CHAIN_FAILED, batchId,
                    new Events.ChainFailed(UUID.randomUUID(), e.batchId(), ex.getMessage(), maxAttempts, Instant.now()));
        }
    }

    private void publishAnchored(UUID batchId, String root, List<ChainTransaction> written) {
        long block = written.stream().mapToLong(t -> t.blockNo).max().orElse(0);
        kafka.send(Topics.CHAIN_ANCHORED, batchId.toString(), new Events.ChainAnchored(UUID.randomUUID(), batchId, root,
                written.stream().map(t -> t.txId).toList(), block, Instant.now()));
    }

    private void saveProofs(UUID batchId, MerkleTree tree, List<String> hashes) {
        tx.executeWithoutResult(s -> {
            for (int i = 0; i < hashes.size(); i++) {
                try {
                    proofs.save(new MerkleProofEntity(hashes.get(i), batchId, tree.root(), json.writeValueAsString(tree.proof(i))));
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }
        });
    }

    private List<List<String>> chunks(List<String> hashes) {
        List<List<String>> out = new ArrayList<>();
        for (int i = 0; i < hashes.size(); i += chunkSize) out.add(hashes.subList(i, Math.min(hashes.size(), i + chunkSize)));
        return out;
    }

    /** Thu lai voi loi tam thoi (UC10 luong 5a), backoff luy thua 2. */
    <T> T withRetry(Supplier<T> op, String what) {
        long wait = backoffMs;
        for (int attempt = 1; ; attempt++) {
            try {
                return op.get();
            } catch (LedgerException ex) {
                if (!ex.retryable() || attempt >= maxAttempts) throw ex;
                log.warn("Lan {} ghi so cai {} loi: {} - thu lai sau {} ms", attempt, what, ex.getMessage(), wait);
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw ex;
                }
                wait *= 2;
            }
        }
    }
}
