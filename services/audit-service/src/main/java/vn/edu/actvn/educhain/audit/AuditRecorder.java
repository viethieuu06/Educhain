package vn.edu.actvn.educhain.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Ghi moi su kien Kafka vao nhat ky. Su kien tren audit.events mang action/actor ro rang;
 * cac su kien nghiep vu khac duoc ghi voi action = ten chu de.
 */
@Component
class AuditRecorder {
    static final String GENESIS = "0".repeat(64);
    private static final Logger log = LoggerFactory.getLogger(AuditRecorder.class);
    private final AuditLogRepository repo;
    private final ObjectMapper json;

    AuditRecorder(AuditLogRepository repo, ObjectMapper json) {
        this.repo = repo;
        this.json = json;
    }

    @KafkaListener(topics = {"audit.events", "batch.approved", "credential.signed", "chain.anchored", "chain.failed",
            "credential.revoked", "credential.issued"}, concurrency = "1")
    @Transactional
    public synchronized void record(ConsumerRecord<String, String> rec) {
        AuditLog a = new AuditLog();
        a.topic = rec.topic();
        a.payload = rec.value() == null ? "{}" : rec.value();
        a.objectId = rec.key();
        try {
            JsonNode n = json.readTree(a.payload);
            if ("audit.events".equals(rec.topic())) {
                a.service = text(n, "service");
                a.action = text(n, "action");
                a.actor = text(n, "actor");
                a.institutionCode = text(n, "institutionCode");
                a.objectType = text(n, "objectType");
                a.objectId = text(n, "objectId");
                a.detail = text(n, "detail");
            } else {
                a.action = rec.topic().toUpperCase().replace('.', '_');
                a.service = "event-bus";
                a.institutionCode = text(n, "institutionCode");
                a.objectType = rec.topic().startsWith("credential.") && n.has("credentialId") ? "CREDENTIAL" : "BATCH";
                a.objectId = n.has("credentialId") ? text(n, "credentialId") : text(n, "batchId");
            }
        } catch (Exception e) {
            a.action = "UNPARSEABLE_EVENT";
            log.warn("Su kien khong doc duoc tren {}: {}", rec.topic(), e.getMessage());
        }
        if (a.action == null) a.action = "UNKNOWN";
        a.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        a.prevHash = repo.findTopByOrderByIdDesc().map(x -> x.entryHash).orElse(GENESIS);
        a.entryHash = Hashing.sha256Hex(a.canonical());
        repo.save(a);
    }

    private static String text(JsonNode n, String f) {
        JsonNode v = n.get(f);
        return v == null || v.isNull() ? null : v.asText();
    }
}
