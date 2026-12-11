package vn.edu.actvn.educhain.identity;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/** Gui ban ghi nhat ky toi Audit Service qua chu de audit.events (bo sung so voi bao cao de ghi UC01, UC02). */
@Component
public class AuditPublisher {
    public static final String TOPIC = "audit.events";
    private final KafkaTemplate<String, Object> kafka;

    public AuditPublisher(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    public void publish(String action, User actor, String objectType, String objectId) {
        send(action, actor.getUsername(), actor.getInstitutionCode(), objectType, objectId);
    }

    public void publish(String action, String actor, String objectType, String objectId) {
        send(action, actor, null, objectType, objectId);
    }

    private void send(String action, String actor, String inst, String objectType, String objectId) {
        Map<String, Object> e = new java.util.HashMap<>();
        e.put("service", "identity");
        e.put("action", action);
        e.put("actor", actor);
        e.put("institutionCode", inst);
        e.put("objectType", objectType);
        e.put("objectId", objectId);
        e.put("at", Instant.now().toString());
        kafka.send(TOPIC, objectId, e);
    }
}
