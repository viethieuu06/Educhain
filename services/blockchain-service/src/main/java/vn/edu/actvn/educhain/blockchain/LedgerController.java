package vn.edu.actvn.educhain.blockchain;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.blockchain.ledger.LedgerAdapter;
import vn.edu.actvn.educhain.blockchain.ledger.LedgerException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ILedgerService - endpoint noi bo (thiet ke dung gRPC; ban cai dat dung REST noi bo cho gon).
 * revoke/replace la loi goi dong bo: Credential Service cho ket qua truoc khi doi trang thai (muc 4.2.5).
 */
@RestController
@RequestMapping("/internal/ledger")
public class LedgerController {
    private final LedgerAdapter ledger;
    private final ChainTransactionRepository txs;
    private final MerkleProofRepository proofs;
    private final ObjectMapper json;
    private final TransactionTemplate tx;

    public LedgerController(LedgerAdapter ledger, ChainTransactionRepository txs, MerkleProofRepository proofs,
                            ObjectMapper json, TransactionTemplate tx) {
        this.ledger = ledger;
        this.txs = txs;
        this.proofs = proofs;
        this.json = json;
        this.tx = tx;
    }

    public record RevokeRequest(String hash, String reasonCode, String issuerMsp) {}
    public record ReplaceRequest(String oldHash, String newHash, String issuerMsp) {}

    @PostMapping("/revoke")
    public LedgerAdapter.TxResult revoke(@RequestBody RevokeRequest r) {
        LedgerAdapter.TxResult res = ledger.revoke(r.hash(), r.reasonCode(), r.issuerMsp());
        tx.executeWithoutResult(s -> txs.save(new ChainTransaction(res.txId(), null, "REVOKE", res.blockNumber(), r.hash())));
        return res;
    }

    @PostMapping("/replace")
    public LedgerAdapter.TxResult replace(@RequestBody ReplaceRequest r) {
        LedgerAdapter.TxResult res = ledger.replace(r.oldHash(), r.newHash(), r.issuerMsp());
        tx.executeWithoutResult(s -> txs.save(new ChainTransaction(res.txId(), null, "REPLACE", res.blockNumber(), r.oldHash())));
        return res;
    }

    @GetMapping("/records/{hash}")
    public ResponseEntity<LedgerAdapter.LedgerRecord> record(@PathVariable String hash) {
        return ledger.queryRecord(hash).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    /** Duong di Merkle va doi chieu Merkle root voi ban ghi dot tren so cai. */
    @GetMapping("/proofs/{hash}")
    public ResponseEntity<Map<String, Object>> proof(@PathVariable String hash) throws Exception {
        var p = proofs.findById(hash);
        if (p.isEmpty()) return ResponseEntity.notFound().build();
        List<MerkleTree.Step> path = json.readValue(p.get().proofPath, new TypeReference<>() {});
        var batch = ledger.queryBatch(p.get().batchId.toString());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("hash", hash);
        m.put("batchId", p.get().batchId);
        m.put("merkleRoot", p.get().merkleRoot);
        m.put("proof", path);
        m.put("rootOnLedger", batch.map(LedgerAdapter.BatchRecord::merkleRoot).orElse(null));
        m.put("valid", batch.isPresent() && batch.get().merkleRoot().equals(p.get().merkleRoot)
                && MerkleTree.verify(hash, path, p.get().merkleRoot));
        return ResponseEntity.ok(m);
    }

    @GetMapping("/mode")
    public Map<String, String> mode() {
        return Map.of("mode", ledger.mode());
    }

    @ExceptionHandler(LedgerException.class)
    public ResponseEntity<Map<String, String>> ledgerError(LedgerException e) {
        HttpStatus s = switch (e.kind()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case ALREADY_EXISTS, INVALID_STATE -> HttpStatus.CONFLICT;
            case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return ResponseEntity.status(s).body(Map.of("code", "LEDGER_" + e.kind(), "message", e.getMessage()));
    }
}
