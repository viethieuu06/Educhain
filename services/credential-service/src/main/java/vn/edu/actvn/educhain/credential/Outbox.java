package vn.edu.actvn.educhain.credential;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Transactional Outbox: su kien duoc ghi cung giao dich CSDL voi thay doi nghiep vu,
 * relay dinh ky day sang Kafka (dam bao khong mat su kien khi Kafka tam ngung).
 */
@Component
class Outbox {
    private static final Logger log = LoggerFactory.getLogger(Outbox.class);
    private final OutboxRepository repo;
    private final ObjectMapper json;
    private final KafkaTemplate<String, Object> kafka;

    Outbox(OutboxRepository repo, ObjectMapper json, KafkaTemplate<String, Object> kafka) {
        this.repo = repo;
        this.json = json;
        this.kafka = kafka;
    }

    /** Phai duoc goi trong giao dich dang mo cua nghiep vu. */
    @Transactional(propagation = Propagation.MANDATORY)
    void add(String topic, String key, Object event) {
        OutboxEvent e = new OutboxEvent();
        e.topic = topic;
        e.key = key;
        e.eventType = event.getClass().getName();
        try {
            e.payload = json.writeValueAsString(event);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
        repo.save(e);
    }

    /** Ban ghi nhat ky gui cho Audit Service. */
    @Transactional(propagation = Propagation.MANDATORY)
    void audit(String action, String actor, String inst, String objectType, Object objectId, String detail) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("service", "credential");
        m.put("action", action);
        m.put("actor", actor);
        m.put("institutionCode", inst);
        m.put("objectType", objectType);
        m.put("objectId", String.valueOf(objectId));
        m.put("detail", detail);
        m.put("at", Instant.now().toString());
        add("audit.events", String.valueOf(objectId), m);
    }

    @Scheduled(fixedDelayString = "${educhain.outbox.interval-ms:1000}")
    @Transactional
    public void relay() {
        for (OutboxEvent e : repo.findTop100ByPublishedAtIsNullOrderByIdAsc()) {
            try {
                Object payload = json.readValue(e.payload, Class.forName(e.eventType));
                kafka.send(e.topic, e.key, payload).get(10, TimeUnit.SECONDS);
                e.publishedAt = Instant.now();
            } catch (Exception ex) {
                log.warn("Chua day duoc su kien outbox #{} ({}): {}", e.id, e.topic, ex.getMessage());
                return;   // giu thu tu; lan sau thu lai
            }
        }
    }
}
