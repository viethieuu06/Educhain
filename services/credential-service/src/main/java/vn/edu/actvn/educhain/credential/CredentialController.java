package vn.edu.actvn.educhain.credential;

import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** API cho Cong quan tri cua co so dao tao. */
@RestController
@RequestMapping("/api")
class CredentialController {
    private final BatchService batches;
    private final IssuanceWorker worker;
    private final RevocationService revocations;
    private final CorrectionService corrections;
    private final TemplateRepository templates;
    private final CredentialRepository credentials;
    private final Peers peers;
    private final Outbox outbox;

    CredentialController(BatchService batches, IssuanceWorker worker, RevocationService revocations,
                         CorrectionService corrections, TemplateRepository templates, CredentialRepository credentials,
                         Peers peers, Outbox outbox) {
        this.batches = batches;
        this.worker = worker;
        this.revocations = revocations;
        this.corrections = corrections;
        this.templates = templates;
        this.credentials = credentials;
        this.peers = peers;
        this.outbox = outbox;
    }

    // ----- UC05: mau van bang -----
    @GetMapping("/templates")
    List<Map<String, Object>> templates() {
        CurrentUser u = CurrentUser.get().require(CurrentUser.OFFICER, CurrentUser.SIGNER, CurrentUser.ADMIN);
        return templates.findByInstitutionCodeAndActiveTrueOrderByCode(u.institutionCode()).stream().map(Views::template).toList();
    }

    record TemplateRequest(String code, String name, String degreeTitle) {}

    @PostMapping("/templates")
    @Transactional
    Map<String, Object> createTemplate(@RequestBody TemplateRequest r) {
        CurrentUser u = CurrentUser.get().require(CurrentUser.OFFICER);
        if (r.code() == null || !r.code().matches("[A-Z0-9-]{2,30}")) throw ApiException.badRequest("CODE", "Mã mẫu gồm chữ in hoa, số, gạch ngang");
        if (r.name() == null || r.name().isBlank() || r.degreeTitle() == null || r.degreeTitle().isBlank()) {
            throw ApiException.badRequest("REQUIRED", "Thiếu tên mẫu hoặc tiêu đề văn bằng");
        }
        if (templates.findByInstitutionCodeAndCode(u.institutionCode(), r.code()).isPresent()) {
            throw ApiException.conflict("TEMPLATE_EXISTS", "Mã mẫu đã tồn tại");
        }
        DegreeTemplate t = new DegreeTemplate();
        t.institutionCode = u.institutionCode();
        t.code = r.code();
        t.name = r.name().trim();
        t.degreeTitle = r.degreeTitle().trim().toUpperCase();
        templates.save(t);
        outbox.audit("CREATE_TEMPLATE", u.username(), u.institutionCode(), "TEMPLATE", t.id, t.code);
        return Views.template(t);
    }

    // ----- UC06-UC10: dot cap -----
    @PostMapping(value = "/batches/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> importBatch(@RequestParam MultipartFile file, @RequestParam String templateCode,
                                    @RequestParam String decisionNo,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate decisionDate) throws IOException {
        if (file.getSize() > 5L * 1024 * 1024) throw ApiException.badRequest("FILE_TOO_LARGE", "Tệp tối đa 5 MB");
        return batches.importBatch(CurrentUser.get(), templateCode, decisionNo, decisionDate, file.getOriginalFilename(), file.getBytes());
    }

    @GetMapping("/batches")
    List<Map<String, Object>> list() {
        return batches.list(CurrentUser.get());
    }

    @GetMapping("/batches/{id}")
    Map<String, Object> detail(@PathVariable UUID id) {
        return batches.detail(CurrentUser.get(), id);
    }

    @PostMapping("/batches/{id}/submit")
    Map<String, Object> submit(@PathVariable UUID id) {
        return batches.submit(CurrentUser.get(), id);
    }

    record Decision(boolean approve, String reason) {}

    @PostMapping("/batches/{id}/decision")
    Map<String, Object> decide(@PathVariable UUID id, @RequestBody Decision d) {
        return batches.decide(CurrentUser.get(), id, d.approve(), d.reason());
    }

    record IssueRequest(String otp) {}

    @PostMapping("/batches/{id}/issue")
    ResponseEntity<Map<String, Object>> issue(@PathVariable UUID id, @RequestBody IssueRequest r) {
        CurrentUser u = CurrentUser.get();
        Map<String, Object> b = batches.startIssue(u, id, r.otp());
        worker.run(id, u.name());
        return ResponseEntity.accepted().body(b);
    }

    @PostMapping("/batches/{id}/retry")
    ResponseEntity<Map<String, Object>> retry(@PathVariable UUID id) {
        CurrentUser u = CurrentUser.get();
        Map<String, Object> b = batches.retry(u, id);
        worker.run(id, u.name());
        return ResponseEntity.accepted().body(b);
    }

    // ----- Van bang -----
    @GetMapping("/credentials")
    @Transactional(readOnly = true)
    List<Map<String, Object>> search(@RequestParam(defaultValue = "") String q) {
        CurrentUser u = CurrentUser.get().require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        if (q.trim().length() < 2) return List.of();
        return credentials.search(u.has(CurrentUser.ADMIN) ? null : u.institutionCode(), q.trim(), PageRequest.of(0, 50))
                .stream().map(Views::credential).toList();
    }

    @GetMapping("/credentials/{id}")
    @Transactional(readOnly = true)
    Map<String, Object> credential(@PathVariable UUID id) {
        return Views.credential(batches.credentialFor(CurrentUser.get(), id));
    }

    @PutMapping("/credentials/{id}")
    Map<String, Object> update(@PathVariable UUID id, @RequestBody BatchService.CredentialEdit e) {
        return batches.updateCredential(CurrentUser.get(), id, e);
    }

    @DeleteMapping("/credentials/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        batches.deleteCredential(CurrentUser.get(), id);
    }

    @GetMapping(value = "/credentials/{id}/preview", produces = MediaType.APPLICATION_PDF_VALUE)
    ResponseEntity<byte[]> preview(@PathVariable UUID id) throws IOException {
        return pdf(batches.preview(CurrentUser.get(), id), "ban-nhap-" + id + ".pdf");
    }

    @GetMapping(value = "/credentials/{id}/file", produces = MediaType.APPLICATION_PDF_VALUE)
    @Transactional(readOnly = true)
    ResponseEntity<byte[]> file(@PathVariable UUID id) {
        Credential c = batches.credentialFor(CurrentUser.get(), id);
        if (c.fileId == null) throw ApiException.notFound("Tệp văn bằng");
        return pdf(peers.load(c.fileId), "van-bang-" + c.serialNo + ".pdf");
    }

    static ResponseEntity<byte[]> pdf(byte[] bytes, String name) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name + "\"").body(bytes);
    }

    // ----- UC11: thu hoi -----
    @GetMapping("/revocations")
    List<Map<String, Object>> revocations() {
        return revocations.list(CurrentUser.get());
    }

    record RevocationRequestBody(UUID credentialId, String reasonCode, String reasonText, String decisionNo) {}

    @PostMapping("/revocations")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> requestRevocation(@RequestBody RevocationRequestBody r) {
        return revocations.request(CurrentUser.get(), r.credentialId(), r.reasonCode(), r.reasonText(), r.decisionNo());
    }

    record RevocationDecision(boolean approve, String otp, String reason) {}

    @PostMapping("/revocations/{id}/decision")
    Map<String, Object> decideRevocation(@PathVariable UUID id, @RequestBody RevocationDecision d) {
        return revocations.decide(CurrentUser.get(), id, d.approve(), d.otp(), d.reason());
    }

    // ----- UC12: chinh sua, cap lai (phia can bo) -----
    @GetMapping("/corrections")
    List<Map<String, Object>> corrections() {
        return corrections.list(CurrentUser.get());
    }

    record AcceptCorrection(String newSerialNo, String newRegistryNo, String note) {}

    @PostMapping("/corrections/{id}/accept")
    Map<String, Object> accept(@PathVariable UUID id, @RequestBody AcceptCorrection a) {
        return corrections.accept(CurrentUser.get(), id, a.newSerialNo(), a.newRegistryNo(), a.note());
    }

    record RejectCorrection(String note) {}

    @PostMapping("/corrections/{id}/reject")
    Map<String, Object> reject(@PathVariable UUID id, @RequestBody RejectCorrection r) {
        return corrections.reject(CurrentUser.get(), id, r.note());
    }

    // ----- Thong ke (UC20 - phan van bang) -----
    @GetMapping("/stats")
    Map<String, Object> stats() {
        return batches.stats(CurrentUser.get());
    }
}
