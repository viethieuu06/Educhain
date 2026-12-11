package vn.edu.actvn.educhain.credential;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Buoc 2 cua saga phat hanh (Hinh 3.x / muc 5.3.3): sinh PDF -> ky PAdES -> tinh SHA-256 -> luu MinIO
 * cho tung van bang, roi phat credential.signed qua outbox. Moi van bang duoc ghi trong giao dich rieng
 * nen neu dung giua chung, lan thu lai chi xu ly cac van bang chua ky.
 */
@Component
class IssuanceWorker {
    private static final Logger log = LoggerFactory.getLogger(IssuanceWorker.class);
    private final BatchRepository batches;
    private final CredentialRepository credentials;
    private final PdfRenderer renderer;
    private final Peers peers;
    private final Outbox outbox;
    private final TransactionTemplate tx;
    private final BatchService batchService;

    IssuanceWorker(BatchRepository batches, CredentialRepository credentials, PdfRenderer renderer, Peers peers,
                   Outbox outbox, TransactionTemplate tx, BatchService batchService) {
        this.batches = batches;
        this.credentials = credentials;
        this.renderer = renderer;
        this.peers = peers;
        this.outbox = outbox;
        this.tx = tx;
        this.batchService = batchService;
    }

    @Async
    public void run(UUID batchId, String signerName) {
        try {
            IssuanceBatch b = tx.execute(s -> {
                IssuanceBatch x = batches.findById(batchId).orElseThrow();
                x.template.degreeTitle.length();   // nap truoc khi dong phien
                return x;
            });
            Peers.InstitutionInfo inst = peers.institution(b.institutionCode);
            if (inst.mspId() == null) throw new IllegalStateException("Cơ sở đào tạo chưa được gán MSP");
            List<UUID> ids = tx.execute(s -> credentials.findByBatchIdOrderBySerialNo(batchId).stream().map(c -> c.id).toList());
            for (UUID id : ids) {
                signOne(id, b, inst, signerName);
            }
            tx.executeWithoutResult(s -> {
                List<String> hashes = credentials.findByBatchIdOrderBySerialNo(batchId).stream().map(c -> c.sha256Hash).toList();
                outbox.add(Topics.CREDENTIAL_SIGNED, batchId.toString(), new Events.CredentialSigned(UUID.randomUUID(), batchId,
                        b.institutionCode, inst.mspId(), hashes, Instant.now()));
            });
            log.info("Da ky {} van bang cua dot {}, cho ghi so cai", ids.size(), batchId);
        } catch (Exception e) {
            log.error("Ky so dot {} that bai", batchId, e);
            tx.executeWithoutResult(s -> batches.findById(batchId).ifPresent(x -> {
                x.status = Status.FAILED;
                x.failureReason = "Ký số thất bại: " + e.getMessage();
            }));
        }
    }

    private void signOne(UUID id, IssuanceBatch b, Peers.InstitutionInfo inst, String signerName) throws Exception {
        Credential c = tx.execute(s -> {
            Credential x = credentials.findById(id).orElseThrow();
            x.holder.studentCode.length();
            return x;
        });
        if (c.sha256Hash != null) return;   // da ky o lan truoc
        String replaces = tx.execute(s -> batchService.replacesSerial(c));
        byte[] pdf = renderer.render(new PdfRenderer.Input(c, inst.name(), b.template.degreeTitle, b.decisionNo,
                batchService.verifyUrl(c.verifyCode), replaces), false);
        byte[] signed = peers.sign(pdf, b.institutionCode, signerName);
        String hash = Hashing.sha256Hex(signed);
        String fileId = peers.store(signed);
        tx.executeWithoutResult(s -> {
            Credential x = credentials.findById(id).orElseThrow();
            x.sha256Hash = hash;
            x.fileId = fileId;
            x.status = Status.PENDING_CHAIN;
            batches.incrementSigned(b.id);
        });
    }
}
