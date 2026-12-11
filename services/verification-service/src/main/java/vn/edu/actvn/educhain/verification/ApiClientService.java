package vn.edu.actvn.educhain.verification;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.util.Hashing;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.LocalDate;
import java.util.*;

/** Quan ly khoa API cho to chuc tuyen dung (UC16, UC03 phan cap khoa). */
@Service
class ApiClientService {
    private final ApiClientRepository clients;

    ApiClientService(ApiClientRepository clients) {
        this.clients = clients;
    }

    /** Xac thuc khoa va tinh han muc trong ngay; 401 khi sai khoa, 429 khi vuot han muc. */
    @Transactional
    ApiClient authenticate(String apiKey, int units) {
        if (apiKey == null || apiKey.isBlank()) throw new ApiException(HttpStatus.UNAUTHORIZED, "API_KEY_REQUIRED", "Thiếu header X-API-Key");
        ApiClient c = clients.findByKeyHash(Hashing.sha256Hex(apiKey.trim()))
                .filter(x -> x.active)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "API_KEY_INVALID", "Khóa API không hợp lệ hoặc đã bị vô hiệu"));
        LocalDate today = LocalDate.now();
        if (!today.equals(c.usageDate)) {
            c.usageDate = today;
            c.usedToday = 0;
        }
        if (c.usedToday + units > c.dailyLimit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "QUOTA_EXCEEDED",
                    "Vượt hạn mức " + c.dailyLimit + " lượt xác minh mỗi ngày");
        }
        c.usedToday += units;
        return c;
    }

    @Transactional(readOnly = true)
    List<Map<String, Object>> list() {
        return clients.findAllByOrderByCreatedAtDesc().stream().map(ApiClientService::view).toList();
    }

    @Transactional
    Map<String, Object> create(String name, String email, Integer dailyLimit, String createdBy) {
        if (name == null || name.isBlank()) throw ApiException.badRequest("NAME_REQUIRED", "Thiếu tên tổ chức");
        String key = "ek_" + Hashing.randomToken(24);
        ApiClient c = new ApiClient();
        c.name = name.trim();
        c.contactEmail = email;
        c.dailyLimit = dailyLimit == null ? 1000 : Math.max(1, Math.min(dailyLimit, 100_000));
        c.keyPrefix = key.substring(0, 10);
        c.keyHash = Hashing.sha256Hex(key);
        c.createdBy = createdBy;
        clients.save(c);
        Map<String, Object> m = view(c);
        m.put("apiKey", key);   // chi hien thi mot lan
        return m;
    }

    @Transactional
    Map<String, Object> setActive(UUID id, boolean active) {
        ApiClient c = clients.findById(id).orElseThrow(() -> ApiException.notFound("Khách hàng API"));
        c.active = active;
        return view(c);
    }

    static Map<String, Object> view(ApiClient c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id);
        m.put("name", c.name);
        m.put("contactEmail", c.contactEmail);
        m.put("keyPrefix", c.keyPrefix);
        m.put("active", c.active);
        m.put("dailyLimit", c.dailyLimit);
        m.put("usedToday", LocalDate.now().equals(c.usageDate) ? c.usedToday : 0);
        m.put("createdAt", c.createdAt);
        return m;
    }
}
