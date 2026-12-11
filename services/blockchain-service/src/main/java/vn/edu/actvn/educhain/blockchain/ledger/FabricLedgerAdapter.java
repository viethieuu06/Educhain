package vn.edu.actvn.educhain.blockchain.ledger;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.Grpc;
import io.grpc.ManagedChannel;
import io.grpc.TlsChannelCredentials;
import jakarta.annotation.PreDestroy;
import org.hyperledger.fabric.client.*;
import org.hyperledger.fabric.client.identity.Identities;
import org.hyperledger.fabric.client.identity.Identity;
import org.hyperledger.fabric.client.identity.Signers;
import org.hyperledger.fabric.client.identity.X509Identity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Ket noi mang Hyperledger Fabric qua Fabric Gateway SDK (muc 5.3.1).
 * Danh tinh giao dich la danh tinh MSP cau hinh cho service (vi du Org1MSP); chaincode lay MSP cua ben goi
 * tu chung thu giao dich nen tham so issuerMsp/callerMsp chi dung de ghi log o che do nay.
 */
@Component
@ConditionalOnProperty(name = "educhain.ledger.mode", havingValue = "fabric")
public class FabricLedgerAdapter implements LedgerAdapter {
    private static final Logger log = LoggerFactory.getLogger(FabricLedgerAdapter.class);
    private final ManagedChannel channel;
    private final Gateway gateway;
    private final Contract contract;
    private final ObjectMapper json;

    public FabricLedgerAdapter(@Value("${educhain.fabric.peer-endpoint}") String peerEndpoint,
                               @Value("${educhain.fabric.override-authority}") String overrideAuthority,
                               @Value("${educhain.fabric.tls-cert-path}") String tlsCertPath,
                               @Value("${educhain.fabric.msp-id}") String mspId,
                               @Value("${educhain.fabric.cert-path}") String certPath,
                               @Value("${educhain.fabric.key-path}") String keyPath,
                               @Value("${educhain.fabric.channel:edu-channel}") String channelName,
                               @Value("${educhain.fabric.chaincode:credreg}") String chaincode,
                               ObjectMapper json) throws Exception {
        this.json = json;
        this.channel = Grpc.newChannelBuilder(peerEndpoint,
                        TlsChannelCredentials.newBuilder().trustManager(Path.of(tlsCertPath).toFile()).build())
                .overrideAuthority(overrideAuthority).build();
        Identity identity = new X509Identity(mspId, Identities.readX509Certificate(Files.newBufferedReader(firstFile(certPath))));
        this.gateway = Gateway.newInstance()
                .identity(identity)
                .signer(Signers.newPrivateKeySigner(Identities.readPrivateKey(Files.newBufferedReader(firstFile(keyPath)))))
                .hash(Hash.SHA256)
                .connection(channel)
                .evaluateOptions(o -> o.withDeadlineAfter(5, TimeUnit.SECONDS))
                .endorseOptions(o -> o.withDeadlineAfter(15, TimeUnit.SECONDS))
                .submitOptions(o -> o.withDeadlineAfter(5, TimeUnit.SECONDS))
                .commitStatusOptions(o -> o.withDeadlineAfter(1, TimeUnit.MINUTES))
                .connect();
        this.contract = gateway.getNetwork(channelName).getContract(chaincode);
        log.info("Da ket noi Fabric peer {} voi MSP {}, kenh {}, chaincode {}", peerEndpoint, mspId, channelName, chaincode);
    }

    /** Thu muc MSP cua Fabric (signcerts/, keystore/) chua dung mot tep; chap nhan ca duong dan tep lan thu muc. */
    private static Path firstFile(String p) throws Exception {
        Path path = Path.of(p);
        if (!Files.isDirectory(path)) return path;
        try (var s = Files.list(path)) {
            return s.findFirst().orElseThrow(() -> new IllegalStateException("Thu muc rong: " + p));
        }
    }

    @Override
    public String mode() { return "fabric"; }

    @Override
    public TxResult anchorBatch(String batchId, String merkleRoot, String issuerMsp, int totalCount, List<String> hashes) {
        return submit("AnchorBatch", batchId, merkleRoot, Integer.toString(totalCount), toJson(hashes));
    }

    @Override
    public TxResult appendHashes(String batchId, String issuerMsp, List<String> hashes) {
        return submit("AppendHashes", batchId, toJson(hashes));
    }

    @Override
    public TxResult revoke(String hash, String reasonCode, String callerMsp) {
        return submit("Revoke", hash, reasonCode);
    }

    @Override
    public TxResult replace(String oldHash, String newHash, String callerMsp) {
        return submit("Replace", oldHash, newHash);
    }

    @Override
    public Optional<LedgerRecord> queryRecord(String hash) {
        return evaluate("QueryRecord", LedgerRecord.class, hash);
    }

    @Override
    public Optional<BatchRecord> queryBatch(String batchId) {
        return evaluate("QueryBatch", BatchRecord.class, batchId);
    }

    private TxResult submit(String fn, String... args) {
        try {
            SubmittedTransaction tx = contract.newProposal(fn).addArguments(args).build().endorse().submitAsync();
            Status status = tx.getStatus();
            if (!status.isSuccessful()) {
                throw new LedgerException(LedgerException.Kind.UNAVAILABLE, fn + " commit failed: " + status.getCode());
            }
            return new TxResult(tx.getTransactionId(), status.getBlockNumber());
        } catch (EndorseException e) {
            throw classify(fn, e);
        } catch (LedgerException e) {
            throw e;
        } catch (Exception e) {
            throw new LedgerException(LedgerException.Kind.UNAVAILABLE, fn + ": " + e.getMessage(), e);
        }
    }

    private <T> Optional<T> evaluate(String fn, Class<T> type, String... args) {
        try {
            byte[] r = contract.evaluateTransaction(fn, args);
            if (r == null || r.length == 0) return Optional.empty();
            return Optional.of(json.readValue(new String(r, StandardCharsets.UTF_8), type));
        } catch (GatewayException e) {
            if (String.valueOf(e.getMessage()).contains("does not exist")) return Optional.empty();
            throw new LedgerException(LedgerException.Kind.UNAVAILABLE, fn + ": " + e.getMessage(), e);
        } catch (Exception e) {
            throw new LedgerException(LedgerException.Kind.UNAVAILABLE, fn + ": " + e.getMessage(), e);
        }
    }

    /** Loi do chaincode tu choi (vi pham quy tac) khong nen thu lai; loi mang thi thu lai. */
    private LedgerException classify(String fn, EndorseException e) {
        String msg = String.valueOf(e.getMessage());
        if (msg.contains("already anchored")) return new LedgerException(LedgerException.Kind.ALREADY_EXISTS, msg, e);
        if (msg.contains("only issuer") || msg.contains("not allowed")) return new LedgerException(LedgerException.Kind.FORBIDDEN, msg, e);
        if (msg.contains("does not exist")) return new LedgerException(LedgerException.Kind.NOT_FOUND, msg, e);
        if (msg.contains("credential is")) return new LedgerException(LedgerException.Kind.INVALID_STATE, msg, e);
        return new LedgerException(LedgerException.Kind.UNAVAILABLE, fn + ": " + msg, e);
    }

    private String toJson(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @PreDestroy
    public void close() throws InterruptedException {
        gateway.close();
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }
}
