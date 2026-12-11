package vn.edu.actvn.educhain.blockchain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** chain_db.chain_transactions (Hinh 5.13). */
@Entity
@Table(name = "chain_transactions")
class ChainTransaction {
    @Id
    @Column(name = "tx_id", length = 64)
    String txId;
    @Column(name = "batch_id")
    UUID batchId;
    @Column(name = "tx_type", nullable = false, length = 20)
    String txType;
    @Column(name = "block_no")
    long blockNo;
    @Column(nullable = false, length = 20)
    String status;
    @Column(name = "ref_hash", length = 64)
    String refHash;
    @Column(name = "created_at", nullable = false)
    Instant createdAt = Instant.now();

    protected ChainTransaction() {}

    ChainTransaction(String txId, UUID batchId, String txType, long blockNo, String refHash) {
        this.txId = txId;
        this.batchId = batchId;
        this.txType = txType;
        this.blockNo = blockNo;
        this.status = "COMMITTED";
        this.refHash = refHash;
    }
}

/** chain_db.merkle_proofs: duong di Merkle cua tung van bang. */
@Entity
@Table(name = "merkle_proofs")
class MerkleProofEntity {
    @Id
    @Column(name = "sha256_hash", length = 64)
    String hash;
    @Column(name = "batch_id", nullable = false)
    UUID batchId;
    @Column(name = "merkle_root", nullable = false, length = 64)
    String merkleRoot;
    @Column(name = "proof_path", nullable = false, columnDefinition = "text")
    String proofPath;

    protected MerkleProofEntity() {}

    MerkleProofEntity(String hash, UUID batchId, String merkleRoot, String proofPath) {
        this.hash = hash;
        this.batchId = batchId;
        this.merkleRoot = merkleRoot;
        this.proofPath = proofPath;
    }
}
