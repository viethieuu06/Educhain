package vn.edu.actvn.educhain.blockchain.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerStateRepository extends JpaRepository<LedgerState, String> {
    @Query(value = "SELECT nextval('dev_ledger_block_seq')", nativeQuery = true)
    long nextBlock();
}
