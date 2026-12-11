package vn.edu.actvn.educhain.blockchain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Blockchain Service: tinh Merkle root, gui giao dich toi chaincode CredentialRegistry, truy van so cai. */
@SpringBootApplication
public class BlockchainApplication {
    public static void main(String[] args) {
        SpringApplication.run(BlockchainApplication.class, args);
    }
}
