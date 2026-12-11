package vn.edu.actvn.educhain.verification;

import org.springframework.stereotype.Service;
import vn.edu.actvn.educhain.shared.util.Hashing;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.util.*;

/**
 * Luong xac minh (muc 3.3 - QT05). Nguon su that la so cai: trang thai lay tu ban ghi CRED_<hash>
 * tren blockchain, CSDL cua Credential Service chi cung cap thong tin hien thi.
 */
@Service
class VerificationService {
    enum Result { VALID, TAMPERED, REVOKED, REPLACED, NOT_FOUND }

    static final List<String> PUBLIC_FIELDS = List.of("verifyCode", "fullName", "dateOfBirth", "degreeTitle", "major",
            "classification", "graduationYear", "serialNo", "registryNo", "decisionNo", "institutionCode",
            "institutionName", "issuedAt", "revokedAt", "revokeReason", "replacedByCode");

    private final Peers peers;
    private final ResultCache cache;
    private final SignatureVerifier signatures;
    private final VerificationLogRepository logs;

    VerificationService(Peers peers, ResultCache cache, SignatureVerifier signatures, VerificationLogRepository logs) {
        this.peers = peers;
        this.cache = cache;
        this.signatures = signatures;
        this.logs = logs;
    }

    /** Context ghi nhat ky. */
    record Caller(String channel, String clientIp, UUID apiClientId) {}

    // ---------- UC13: theo ma xac minh ----------
    Map<String, Object> byCode(String rawCode, Caller caller) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[2-9A-HJ-NP-Z]{12}")) {
            throw ApiException.badRequest("CODE_FORMAT", "Mã xác minh gồm 12 ký tự chữ và số");
        }
        Optional<String> cachedHash = cache.hashForCode(code);
        if (cachedHash.isPresent()) {
            Optional<Map<String, Object>> hit = cache.get(cachedHash.get());
            if (hit.isPresent()) return finish(new LinkedHashMap<>(hit.get()), caller);
        }
        Optional<Map<String, Object>> cred = peers.credentialByCode(code);
        if (cred.isEmpty()) return finish(notFound("Không tìm thấy văn bằng với mã xác minh này"), caller);
        String hash = (String) cred.get().get("sha256Hash");
        cache.putCode(code, hash);
        return finish(evaluate(cred.get()), caller);
    }

    // ---------- UC14: theo tep PDF ----------
    Map<String, Object> byFile(byte[] pdf, Caller caller) {
        if (pdf.length < 5 || !new String(pdf, 0, 5).startsWith("%PDF")) {
            throw ApiException.badRequest("NOT_PDF", "Tệp tải lên không phải PDF");
        }
        String hash = Hashing.sha256Hex(pdf);
        Optional<Map<String, Object>> cred = peers.credentialByHash(hash);
        if (cred.isPresent()) {
            Map<String, Object> out = evaluate(cred.get());
            SignatureVerifier.Check sig = signatures.check(pdf, peers.institutionCertificates((String) cred.get().get("institutionCode")));
            out.put("signature", sig);
            out.put("fileHash", hash);
            if (!sig.ok()) {
                out.put("result", Result.TAMPERED.name());
                out.put("message", "Chữ ký số trên tệp không hợp lệ");
            }
            return finish(out, caller);
        }
        // Khong khop gia tri bam: neu tep mang ma xac minh cua mot van bang that -> da bi chinh sua
        SignatureVerifier.Check sig = signatures.check(pdf, List.of());
        if (sig.verifyCode() != null) {
            Optional<Map<String, Object>> original = peers.credentialByCode(sig.verifyCode());
            if (original.isPresent()) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("result", Result.TAMPERED.name());
                out.put("message", "Tệp đã bị chỉnh sửa so với bản gốc được cấp. Thông tin dưới đây là của văn bằng gốc.");
                out.put("credential", publicView(original.get()));
                out.put("credentialId", original.get().get("id"));
                out.put("signature", sig);
                out.put("fileHash", hash);
                out.put("checkedAt", Instant.now().toString());
                return finish(out, caller);
            }
        }
        Map<String, Object> out = notFound("Văn bằng không có trong hệ thống EduChain");
        out.put("fileHash", hash);
        return finish(out, caller);
    }

    /** Dung cho API hang loat: doi tac gui gia tri bam SHA-256 cua tep. */
    Map<String, Object> byHash(String rawHash, Caller caller) {
        String hash = rawHash == null ? "" : rawHash.trim().toLowerCase(Locale.ROOT);
        if (!hash.matches("[0-9a-f]{64}")) throw ApiException.badRequest("HASH_FORMAT", "Giá trị băm SHA-256 gồm 64 ký tự hex");
        return peers.credentialByHash(hash).map(c -> finish(evaluate(c), caller))
                .orElseGet(() -> finish(notFound("Không tìm thấy văn bằng với giá trị băm này"), caller));
    }

    // ---------- UC15: lien ket chia se ----------
    Map<String, Object> byShare(String token, Caller caller) {
        UUID id = peers.resolveShare(token);
        Map<String, Object> cred = peers.credentialById(id).orElseThrow(() -> ApiException.notFound("Văn bằng"));
        return finish(evaluate(cred), caller);
    }

    // ---------- loi ----------
    Map<String, Object> evaluate(Map<String, Object> cred) {
        String hash = (String) cred.get("sha256Hash");
        Optional<Map<String, Object>> hit = cache.get(hash);
        if (hit.isPresent()) return new LinkedHashMap<>(hit.get());

        Map<String, Object> out = new LinkedHashMap<>();
        Optional<Map<String, Object>> rec = peers.ledgerRecord(hash);
        if (rec.isEmpty()) {
            out = notFound("Văn bằng chưa được ghi nhận trên sổ cái blockchain");
            out.put("credentialId", cred.get("id"));
            out.put("institutionCode", cred.get("institutionCode"));
            return out;
        }
        String ledgerStatus = (String) rec.get().get("status");
        Result r = switch (ledgerStatus) {
            case "ISSUED" -> Result.VALID;
            case "REVOKED" -> Result.REVOKED;
            case "REPLACED" -> Result.REPLACED;
            default -> Result.NOT_FOUND;
        };
        out.put("result", r.name());
        out.put("message", switch (r) {
            case VALID -> "Văn bằng hợp lệ, do cơ sở đào tạo cấp và đang có hiệu lực";
            case REVOKED -> "Văn bằng đã bị thu hồi";
            case REPLACED -> "Văn bằng đã được thay thế bằng văn bằng đính chính";
            default -> "Trạng thái trên sổ cái không xác định";
        });
        out.put("credentialId", cred.get("id"));
        out.put("institutionCode", cred.get("institutionCode"));
        out.put("credential", publicView(cred));
        Map<String, Object> ledger = new LinkedHashMap<>();
        ledger.put("status", ledgerStatus);
        ledger.put("txId", cred.get("txId"));
        ledger.put("batchId", rec.get().get("batchId"));
        ledger.put("issuerMsp", rec.get().get("issuerMsp"));
        ledger.put("anchoredAt", rec.get().get("issuedAt"));
        ledger.put("revokedAt", rec.get().get("revokedAt"));
        ledger.put("reasonCode", rec.get().get("reasonCode"));
        peers.merkleProof(hash).ifPresent(p -> {
            ledger.put("merkleRoot", p.get("merkleRoot"));
            ledger.put("merkleProofValid", p.get("valid"));
        });
        ledger.put("sha256Hash", hash);
        out.put("ledger", ledger);
        out.put("checkedAt", Instant.now().toString());
        cache.put(hash, out);
        return out;
    }

    static Map<String, Object> publicView(Map<String, Object> cred) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String f : PUBLIC_FIELDS) if (cred.get(f) != null) m.put(f, cred.get(f));
        return m;
    }

    static Map<String, Object> notFound(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("result", Result.NOT_FOUND.name());
        m.put("message", message);
        m.put("checkedAt", Instant.now().toString());
        return m;
    }

    private Map<String, Object> finish(Map<String, Object> out, Caller caller) {
        VerificationLog l = new VerificationLog();
        l.channel = caller.channel();
        l.result = (String) out.get("result");
        Object id = out.get("credentialId");
        l.credentialId = id == null ? null : UUID.fromString(id.toString());
        l.institutionCode = (String) out.get("institutionCode");
        l.apiClientId = caller.apiClientId();
        l.clientIpHash = caller.clientIp() == null ? null : Hashing.sha256Hex(caller.clientIp());
        logs.save(l);
        out.remove("credentialId");
        return out;
    }
}
