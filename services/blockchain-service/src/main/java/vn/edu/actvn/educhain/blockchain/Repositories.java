package vn.edu.actvn.educhain.blockchain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface ChainTransactionRepository extends JpaRepository<ChainTransaction, String> {
    List<ChainTransaction> findByBatchIdAndTxTypeInOrderByBlockNo(UUID batchId, List<String> types);
}

interface MerkleProofRepository extends JpaRepository<MerkleProofEntity, String> {
}
