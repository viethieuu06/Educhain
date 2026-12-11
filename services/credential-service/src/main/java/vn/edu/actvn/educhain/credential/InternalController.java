package vn.edu.actvn.educhain.credential;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.*;

/** Endpoint noi bo cho Verification Service va Wallet Service (bao ve bang X-Internal-Token). */
@RestController
@RequestMapping("/internal")
class InternalController {
    private final CredentialRepository credentials;
    private final CorrectionService corrections;
    private final Peers peers;
    private final Map<String, String> institutionNames = new java.util.concurrent.ConcurrentHashMap<>();

    InternalController(CredentialRepository credentials, CorrectionService corrections, Peers peers) {
        this.credentials = credentials;
        this.corrections = corrections;
        this.peers = peers;
    }

    private Map<String, Object> view(Credential c) {
        Map<String, Object> m = Views.credential(c);
        m.put("institutionName", institutionNames.computeIfAbsent(c.institutionCode, k -> peers.institution(k).name()));
        m.put("fileId", c.fileId);
        if (c.replacedById != null) credentials.findById(c.replacedById).ifPresent(n -> m.put("replacedByCode", n.verifyCode));
        return m;
    }

    @GetMapping("/credentials/by-hash/{hash}")
    @Transactional(readOnly = true)
    ResponseEntity<Map<String, Object>> byHash(@PathVariable String hash) {
        return credentials.findBySha256Hash(hash.toLowerCase(Locale.ROOT)).map(c -> ResponseEntity.ok(view(c)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/credentials/by-code/{code}")
    @Transactional(readOnly = true)
    ResponseEntity<Map<String, Object>> byCode(@PathVariable String code) {
        return credentials.findByVerifyCode(code.toUpperCase(Locale.ROOT))
                .filter(c -> c.sha256Hash != null)
                .map(c -> ResponseEntity.ok(view(c)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/credentials/{id}")
    @Transactional(readOnly = true)
    ResponseEntity<Map<String, Object>> byId(@PathVariable UUID id) {
        return credentials.findById(id).filter(c -> c.sha256Hash != null).map(c -> ResponseEntity.ok(view(c)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/credentials/{id}/file")
    @Transactional(readOnly = true)
    ResponseEntity<byte[]> file(@PathVariable UUID id) {
        Credential c = credentials.findById(id).orElseThrow(() -> ApiException.notFound("Văn bằng"));
        if (c.fileId == null) throw ApiException.notFound("Tệp văn bằng");
        return CredentialController.pdf(peers.load(c.fileId), "van-bang-" + c.serialNo + ".pdf");
    }

    @GetMapping("/holders/{inst}/{studentCode}/credentials")
    @Transactional(readOnly = true)
    List<Map<String, Object>> holderCredentials(@PathVariable String inst, @PathVariable String studentCode) {
        return credentials.findIssuedForHolder(inst, studentCode).stream().map(this::view).toList();
    }

    @PostMapping("/corrections")
    Map<String, Object> createCorrection(@RequestBody CorrectionService.NewCorrection n) {
        return corrections.create(n);
    }

    @GetMapping("/corrections")
    List<Map<String, Object>> holderCorrections(@RequestParam String username) {
        return corrections.forHolder(username);
    }
}
