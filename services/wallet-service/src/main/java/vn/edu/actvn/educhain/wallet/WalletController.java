package vn.edu.actvn.educhain.wallet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.util.Hashing;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
class WalletController {
    static final int MIN_DAYS = 1, MAX_DAYS = 30;
    private final CredentialClient credentials;
    private final ShareLinkRepository links;
    private final String publicBaseUrl;

    WalletController(CredentialClient credentials, ShareLinkRepository links,
                     @Value("${educhain.public-base-url:http://localhost:3000}") String publicBaseUrl) {
        this.credentials = credentials;
        this.links = links;
        this.publicBaseUrl = publicBaseUrl;
    }

    private static CurrentUser holder() {
        return CurrentUser.get().require(CurrentUser.HOLDER);
    }

    // ----- UC09: xem vi van bang -----
    @GetMapping("/api/wallet/credentials")
    List<Map<String, Object>> list() {
        return credentials.mine(holder());
    }

    @GetMapping(value = "/api/wallet/credentials/{id}/file", produces = MediaType.APPLICATION_PDF_VALUE)
    ResponseEntity<byte[]> file(@PathVariable UUID id) {
        Map<String, Object> c = credentials.owned(holder(), id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"van-bang-" + c.get("serialNo") + ".pdf\"")
                .body(credentials.file(id));
    }

    // ----- UC10/UC11: tao va thu hoi lien ket chia se -----
    record NewLink(UUID credentialId, Integer days) {}

    @PostMapping("/api/wallet/share-links")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    Map<String, Object> create(@RequestBody NewLink r) {
        CurrentUser u = holder();
        int days = r.days() == null ? 7 : r.days();
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw ApiException.badRequest("SHARE_DAYS", "Thời hạn chia sẻ từ " + MIN_DAYS + " đến " + MAX_DAYS + " ngày (BR09)");
        }
        Map<String, Object> c = credentials.owned(u, r.credentialId());
        if (!"ISSUED".equals(c.get("status"))) throw ApiException.conflict("CREDENTIAL_STATE", "Chỉ chia sẻ văn bằng đang có hiệu lực");
        String token = Hashing.randomToken(24);
        ShareLink l = new ShareLink();
        l.credentialId = r.credentialId();
        l.ownerUsername = u.username();
        l.tokenHash = Hashing.sha256Hex(token);
        l.tokenHint = token.substring(0, 6);
        l.expiresAt = Instant.now().plus(days, ChronoUnit.DAYS);
        links.save(l);
        Map<String, Object> m = view(l);
        m.put("token", token);   // chi tra ve mot lan
        m.put("url", publicBaseUrl + "/verify/s/" + token);
        return m;
    }

    @GetMapping("/api/wallet/share-links")
    @Transactional(readOnly = true)
    List<Map<String, Object>> mine() {
        return links.findByOwnerUsernameOrderByCreatedAtDesc(holder().username()).stream().map(WalletController::view).toList();
    }

    @DeleteMapping("/api/wallet/share-links/{id}")
    @Transactional
    Map<String, Object> revoke(@PathVariable UUID id) {
        CurrentUser u = holder();
        ShareLink l = links.findById(id).filter(x -> x.ownerUsername.equals(u.username()))
                .orElseThrow(() -> ApiException.notFound("Liên kết chia sẻ"));
        l.revoked = true;
        return view(l);
    }

    static Map<String, Object> view(ShareLink l) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", l.id);
        m.put("credentialId", l.credentialId);
        m.put("tokenHint", l.tokenHint + "…");
        m.put("expiresAt", l.expiresAt);
        m.put("revoked", l.revoked);
        m.put("active", l.usable(Instant.now()));
        m.put("accessCount", l.accessCount);
        m.put("lastAccessAt", l.lastAccessAt);
        m.put("createdAt", l.createdAt);
        return m;
    }

    // ----- UC17: yeu cau dinh chinh -----
    record CorrectionBody(UUID credentialId, String fieldName, String requestedValue, String explanation) {}

    @PostMapping("/api/wallet/corrections")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> requestCorrection(@RequestBody CorrectionBody b) {
        CurrentUser u = holder();
        credentials.owned(u, b.credentialId());
        Map<String, Object> body = new HashMap<>();
        body.put("credentialId", b.credentialId());
        body.put("username", u.username());
        body.put("institutionCode", u.institutionCode());
        body.put("fieldName", b.fieldName());
        body.put("requestedValue", b.requestedValue());
        body.put("explanation", b.explanation());
        return credentials.createCorrection(body);
    }

    @GetMapping("/api/wallet/corrections")
    List<Map<String, Object>> corrections() {
        return credentials.corrections(holder().username());
    }

    // ----- Noi bo: Verification Service phan giai token -----
    @GetMapping("/internal/share-links/resolve/{token}")
    @Transactional
    ResponseEntity<Map<String, Object>> resolve(@PathVariable String token) {
        Optional<ShareLink> l = links.findByTokenHash(Hashing.sha256Hex(token));
        if (l.isEmpty()) return ResponseEntity.notFound().build();
        Instant now = Instant.now();
        if (!l.get().usable(now)) return ResponseEntity.status(HttpStatus.GONE).body(Map.of("code", "SHARE_EXPIRED"));
        l.get().accessCount++;
        l.get().lastAccessAt = now;
        return ResponseEntity.ok(Map.of("credentialId", l.get().credentialId.toString()));
    }
}
