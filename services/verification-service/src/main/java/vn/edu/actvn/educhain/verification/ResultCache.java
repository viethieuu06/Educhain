package vn.edu.actvn.educhain.verification;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Bo nho dem Redis cho ket qua truy van so cai (NFR01: phan hoi duoi 2 giay).
 * TTL 300 giay; bi xoa ngay khi nhan credential.revoked. Redis loi thi bo qua bo nho dem.
 */
@Component
class ResultCache {
    private static final Logger log = LoggerFactory.getLogger(ResultCache.class);
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final Duration ttl;

    ResultCache(StringRedisTemplate redis, ObjectMapper json, @Value("${educhain.verify.cache-ttl-seconds:300}") long ttlSeconds) {
        this.redis = redis;
        this.json = json;
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    Optional<Map<String, Object>> get(String hash) {
        try {
            String v = redis.opsForValue().get("vr:hash:" + hash);
            return v == null ? Optional.empty() : Optional.of(json.readValue(v, new TypeReference<>() {}));
        } catch (Exception e) {
            log.debug("Bo qua cache: {}", e.getMessage());
            return Optional.empty();
        }
    }

    void put(String hash, Map<String, Object> value) {
        try {
            redis.opsForValue().set("vr:hash:" + hash, json.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.debug("Khong ghi duoc cache: {}", e.getMessage());
        }
    }

    Optional<String> hashForCode(String code) {
        try {
            return Optional.ofNullable(redis.opsForValue().get("vr:code:" + code));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    void putCode(String code, String hash) {
        try {
            redis.opsForValue().set("vr:code:" + code, hash, Duration.ofDays(1));   // anh xa ma -> hash khong doi
        } catch (Exception e) {
            log.debug("Khong ghi duoc cache: {}", e.getMessage());
        }
    }

    void evict(String hash) {
        try {
            redis.delete("vr:hash:" + hash);
        } catch (Exception e) {
            log.warn("Khong xoa duoc cache cho {}: {}", hash, e.getMessage());
        }
    }

    @KafkaListener(topics = Topics.CREDENTIAL_REVOKED)
    public void onRevoked(Events.CredentialRevoked e) {
        if (e.sha256Hash() != null) evict(e.sha256Hash());
    }
}
