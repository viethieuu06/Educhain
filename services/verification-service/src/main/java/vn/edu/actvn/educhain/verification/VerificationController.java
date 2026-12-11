package vn.edu.actvn.educhain.verification;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
class VerificationController {
    static final int MAX_BULK = 100;
    private final VerificationService service;
    private final ApiClientService apiClients;
    private final VerificationLogRepository logs;

    VerificationController(VerificationService service, ApiClientService apiClients, VerificationLogRepository logs) {
        this.service = service;
        this.apiClients = apiClients;
        this.logs = logs;
    }

    static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        return xff != null && !xff.isBlank() ? xff.split(",")[0].trim() : req.getRemoteAddr();
    }

    // ----- Cong xac minh cong khai (khong can dang nhap) -----
    @GetMapping("/api/verify/code/{code}")
    Map<String, Object> byCode(@PathVariable String code, HttpServletRequest req) {
        return service.byCode(code, new VerificationService.Caller("CODE", clientIp(req), null));
    }

    @PostMapping(value = "/api/verify/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Map<String, Object> byFile(@RequestParam MultipartFile file, HttpServletRequest req) throws IOException {
        if (file.getSize() > 10L * 1024 * 1024) throw ApiException.badRequest("FILE_TOO_LARGE", "Tệp tối đa 10 MB");
        return service.byFile(file.getBytes(), new VerificationService.Caller("FILE", clientIp(req), null));
    }

    @GetMapping("/api/verify/share/{token}")
    Map<String, Object> byShare(@PathVariable String token, HttpServletRequest req) {
        if (!token.matches("[A-Za-z0-9_-]{20,64}")) throw ApiException.notFound("Liên kết chia sẻ");
        return service.byShare(token, new VerificationService.Caller("SHARE", clientIp(req), null));
    }

    // ----- UC18: API xac minh hang loat cho doi tac -----
    record BulkItem(String code, String hash) {}

    record BulkRequest(List<BulkItem> items) {}

    @PostMapping("/api/v1/verify/bulk")
    Map<String, Object> bulk(@RequestHeader(value = "X-API-Key", required = false) String apiKey,
                             @RequestBody BulkRequest body, HttpServletRequest req) {
        if (body == null || body.items() == null || body.items().isEmpty()) {
            throw ApiException.badRequest("EMPTY", "Danh sách cần xác minh rỗng");
        }
        if (body.items().size() > MAX_BULK) throw ApiException.badRequest("TOO_MANY", "Tối đa " + MAX_BULK + " mục mỗi yêu cầu");
        ApiClient client = apiClients.authenticate(apiKey, body.items().size());
        var caller = new VerificationService.Caller("API", clientIp(req), client.id);
        List<Map<String, Object>> results = new ArrayList<>();
        for (BulkItem item : body.items()) {
            Map<String, Object> r;
            try {
                if (item.code() != null) r = service.byCode(item.code(), caller);
                else if (item.hash() != null) r = service.byHash(item.hash(), caller);
                else throw ApiException.badRequest("ITEM", "Mỗi mục cần code hoặc hash");
            } catch (ApiException e) {
                if (e.getStatus().is5xxServerError()) throw e;
                r = new LinkedHashMap<>();
                r.put("result", "ERROR");
                r.put("message", e.getMessage());
            }
            Map<String, Object> withInput = new LinkedHashMap<>();
            withInput.put("input", item.code() != null ? item.code() : item.hash());
            withInput.putAll(r);
            results.add(withInput);
        }
        return Map.of("count", results.size(), "results", results, "checkedAt", Instant.now().toString());
    }

    // ----- Quan tri khach hang API (ADMIN) -----
    @GetMapping("/api/admin/api-clients")
    List<Map<String, Object>> clients() {
        CurrentUser.get().require(CurrentUser.ADMIN);
        return apiClients.list();
    }

    record NewClient(String name, String contactEmail, Integer dailyLimit) {}

    @PostMapping("/api/admin/api-clients")
    Map<String, Object> create(@RequestBody NewClient r) {
        CurrentUser u = CurrentUser.get().require(CurrentUser.ADMIN);
        return apiClients.create(r.name(), r.contactEmail(), r.dailyLimit(), u.username());
    }

    record ActiveFlag(boolean active) {}

    @PatchMapping("/api/admin/api-clients/{id}")
    Map<String, Object> setActive(@PathVariable UUID id, @RequestBody ActiveFlag f) {
        CurrentUser.get().require(CurrentUser.ADMIN);
        return apiClients.setActive(id, f.active());
    }

    // ----- UC20: thong ke xac minh -----
    @GetMapping("/api/admin/verification-stats")
    @Transactional(readOnly = true)
    Map<String, Object> stats(@RequestParam(defaultValue = "30") int days) {
        CurrentUser u = CurrentUser.get().require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        String inst = u.has(CurrentUser.ADMIN) ? null : u.institutionCode();
        Instant since = Instant.now().minus(Math.max(1, Math.min(days, 365)), ChronoUnit.DAYS);
        Map<String, Long> byResult = new TreeMap<>(), byChannel = new TreeMap<>();
        long total = 0;
        for (Object[] row : logs.summary(since, inst)) {
            long n = (Long) row[2];
            byResult.merge((String) row[0], n, Long::sum);
            byChannel.merge((String) row[1], n, Long::sum);
            total += n;
        }
        List<Map<String, Object>> perDay = new ArrayList<>();
        for (Object[] row : logs.perDay(since, inst)) perDay.add(Map.of("date", row[0].toString(), "count", ((Number) row[1]).longValue()));
        return Map.of("days", days, "total", total, "byResult", byResult, "byChannel", byChannel, "perDay", perDay);
    }
}
