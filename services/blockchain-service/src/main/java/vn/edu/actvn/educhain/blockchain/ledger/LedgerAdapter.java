package vn.edu.actvn.educhain.blockchain.ledger;

import java.util.List;
import java.util.Optional;

/**
 * Cong giao tiep voi so cai (BlockchainGateway trong mo hinh phan tich).
 * Hai cai dat: FabricLedgerAdapter (mang Hyperledger Fabric that) va LocalLedgerAdapter (mo phong, cung quy tac chaincode).
 */
public interface LedgerAdapter {

    record TxResult(String txId, long blockNumber) {}

    /** Ban ghi CRED_<hash> trong world state (Bang 5.5). */
    record LedgerRecord(String batchId, String issuerMsp, String status, String issuedAt,
                        String revokedAt, String reasonCode, String replacedBy) {}

    record BatchRecord(String merkleRoot, String issuerMsp, int count, String anchoredAt) {}

    TxResult anchorBatch(String batchId, String merkleRoot, String issuerMsp, int totalCount, List<String> hashes);

    TxResult appendHashes(String batchId, String issuerMsp, List<String> hashes);

    TxResult revoke(String hash, String reasonCode, String callerMsp);

    TxResult replace(String oldHash, String newHash, String callerMsp);

    Optional<LedgerRecord> queryRecord(String hash);

    Optional<BatchRecord> queryBatch(String batchId);

    String mode();
}
