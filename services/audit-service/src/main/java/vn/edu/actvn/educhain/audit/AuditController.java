package vn.edu.actvn.educhain.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** UC18 - Tra cuu nhat ky: ADMIN xem toan he thong, lanh dao CSDT xem du lieu CSDT minh. */
@RestController
@RequestMapping("/api/audit")
class AuditController {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private final AuditLogRepository repo;

    AuditController(AuditLogRepository repo) {
        this.repo = repo;
    }

    @GetMapping
    @Transactional(readOnly = true)
    Map<String, Object> search(@RequestParam(required = false) String action,
                               @RequestParam(required = false) String actor,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "50") int size) {
        CurrentUser u = CurrentUser.get().require(CurrentUser.ADMIN, CurrentUser.SIGNER);
        String inst = u.has(CurrentUser.ADMIN) ? null : u.institutionCode();
        Instant f = (from == null ? LocalDate.now(VN).minusDays(30) : from).atStartOfDay(VN).toInstant();
        Instant t = (to == null ? LocalDate.now(VN) : to).plusDays(1).atStartOfDay(VN).toInstant();
        Page<AuditLog> p = repo.search(inst, blank(action), blank(actor), f, t,
                PageRequest.of(Math.max(page, 0), Math.max(1, Math.min(size, 200))));
        List<Map<String, Object>> items = p.getContent().stream().map(AuditController::view).toList();
        return Map.of("items", items, "page", p.getNumber(), "totalPages", p.getTotalPages(), "totalItems", p.getTotalElements());
    }

    /** Kiem tra toan ven chuoi bam cua nhat ky (ADMIN). */
    @GetMapping("/verify-chain")
    @Transactional(readOnly = true)
    Map<String, Object> verifyChain() {
        CurrentUser.get().require(CurrentUser.ADMIN);
        AtomicReference<String> prev = new AtomicReference<>(AuditRecorder.GENESIS);
        long[] count = {0};
        Long[] brokenAt = {null};
        try (var s = repo.streamAll()) {
            s.forEach(a -> {
                count[0]++;
                if (brokenAt[0] != null) return;
                if (!a.prevHash.equals(prev.get()) || !a.entryHash.equals(Hashing.sha256Hex(a.canonical()))) brokenAt[0] = a.id;
                prev.set(a.entryHash);
            });
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("entries", count[0]);
        m.put("intact", brokenAt[0] == null);
        m.put("brokenAtId", brokenAt[0]);
        return m;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static Map<String, Object> view(AuditLog a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.id);
        m.put("time", a.createdAt);
        m.put("service", a.service);
        m.put("action", a.action);
        m.put("actor", a.actor);
        m.put("institutionCode", a.institutionCode);
        m.put("objectType", a.objectType);
        m.put("objectId", a.objectId);
        m.put("detail", a.detail);
        m.put("entryHash", a.entryHash);
        return m;
    }
}
