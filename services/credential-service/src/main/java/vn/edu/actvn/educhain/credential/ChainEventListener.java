package vn.edu.actvn.educhain.credential;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Buoc 3 cua saga: nhan ket qua ghi so cai tu Blockchain Service (consumer luy dang). */
@Component
class ChainEventListener {
    private static final Logger log = LoggerFactory.getLogger(ChainEventListener.class);
    private final BatchRepository batches;
    private final CredentialRepository credentials;
    private final ProcessedEventRepository processed;
    private final Outbox outbox;
    private final Peers peers;
    private final BatchService batchService;
    private final int chunkSize;

    ChainEventListener(BatchRepository batches, CredentialRepository credentials, ProcessedEventRepository processed,
                       Outbox outbox, Peers peers, BatchService batchService,
                       @org.springframework.beans.factory.annotation.Value("${educhain.ledger.chunk-size:200}") int chunkSize) {
        this.batches = batches;
        this.credentials = credentials;
        this.processed = processed;
        this.outbox = outbox;
        this.peers = peers;
        this.batchService = batchService;
        this.chunkSize = chunkSize;
    }

    @KafkaListener(topics = Topics.CHAIN_ANCHORED)
    @Transactional
    public void onAnchored(Events.ChainAnchored e) {
        if (processed.existsById(e.eventId())) return;
        processed.save(new ProcessedEvent(e.eventId()));
        IssuanceBatch b = batches.findById(e.batchId()).orElse(null);
        if (b == null || Status.ISSUED.equals(b.status)) return;

        Instant now = Instant.now();
        b.status = Status.ISSUED;
        b.merkleRoot = e.merkleRoot();
        b.txIds = String.join(",", e.txIds());
        b.blockNo = e.blockNumber();
        b.issuedAt = now;
        List<Credential> list = credentials.findByBatchIdOrderBySerialNo(b.id);
        for (int i = 0; i < list.size(); i++) {
            Credential c = list.get(i);
            c.status = Status.ISSUED;
            c.issuedAt = now;
            c.txId = e.txIds().get(Math.min(i / chunkSize, e.txIds().size() - 1));
            outbox.add(Topics.CREDENTIAL_ISSUED, c.id.toString(), new Events.CredentialIssued(UUID.randomUUID(), c.id,
                    c.institutionCode, c.holder.studentCode, c.fullName, c.holder.email, now));
            if (c.holder.email != null) {
                outbox.add(Topics.NOTIFICATION_REQUESTED, c.id.toString(), new Events.NotificationRequested(UUID.randomUUID(),
                        c.holder.email, "[EduChain] Văn bằng của bạn đã được phát hành",
                        "Chào " + c.fullName + ",\n\n" + b.template.degreeTitle + " số hiệu " + c.serialNo
                                + " của bạn đã được phát hành và ghi nhận trên sổ cái blockchain.\n"
                                + "Mã xác minh: " + c.verifyCode + "\nTra cứu: " + batchService.verifyUrl(c.verifyCode) + "\n",
                        now));
            }
        }
        if (b.replacesCredentialId != null && list.size() == 1) replaceOld(b, list.get(0));
        outbox.audit("BATCH_ANCHORED", "blockchain-service", b.institutionCode, "BATCH", b.id,
                "Merkle root " + e.merkleRoot() + ", khối " + e.blockNumber());
        log.info("Dot {} da phat hanh ({} van bang)", b.id, list.size());
    }

    /** UC12: van bang dinh chinh da len so cai -> danh dau van bang cu REPLACED tren so cai va CSDL. */
    private void replaceOld(IssuanceBatch b, Credential fresh) {
        Credential old = credentials.findById(b.replacesCredentialId).orElse(null);
        if (old == null || !Status.ISSUED.equals(old.status)) return;
        try {
            Peers.InstitutionInfo inst = peers.institution(old.institutionCode);
            peers.ledgerReplace(old.sha256Hash, fresh.sha256Hash, inst.mspId());
            old.status = Status.REPLACED;
            old.replacedById = fresh.id;
            outbox.add(Topics.CREDENTIAL_REVOKED, old.id.toString(), new Events.CredentialRevoked(UUID.randomUUID(), old.id,
                    old.sha256Hash, old.institutionCode, "REPLACED", null, Instant.now()));
        } catch (Exception ex) {
            log.error("Chua cap nhat thay the tren so cai cho van bang {}", old.id, ex);
            b.failureReason = "Văn bằng mới đã phát hành nhưng chưa đánh dấu thay thế văn bằng cũ trên sổ cái: " + ex.getMessage();
        }
    }

    @KafkaListener(topics = Topics.CHAIN_FAILED)
    @Transactional
    public void onFailed(Events.ChainFailed e) {
        if (processed.existsById(e.eventId())) return;
        processed.save(new ProcessedEvent(e.eventId()));
        batches.findById(e.batchId()).ifPresent(b -> {
            if (Status.ISSUED.equals(b.status)) return;
            b.status = Status.FAILED;
            b.failureReason = "Ghi sổ cái thất bại sau " + e.attempts() + " lần: " + e.reason();
            outbox.audit("BATCH_CHAIN_FAILED", "blockchain-service", b.institutionCode, "BATCH", b.id, b.failureReason);
        });
    }
}
