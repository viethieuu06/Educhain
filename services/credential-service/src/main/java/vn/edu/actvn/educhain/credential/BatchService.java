package vn.edu.actvn.educhain.credential;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.util.Hashing;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/** Nghiep vu dot cap: nhap danh sach, chinh sua, trinh duyet, phe duyet, phat hanh (UC06-UC10). */
@Service
class BatchService {
    private final TemplateRepository templates;
    private final BatchRepository batches;
    private final HolderRepository holders;
    private final CredentialRepository credentials;
    private final Outbox outbox;
    private final Peers peers;
    private final PdfRenderer renderer;
    private final String publicBaseUrl;

    BatchService(TemplateRepository templates, BatchRepository batches, HolderRepository holders,
                 CredentialRepository credentials, Outbox outbox, Peers peers, PdfRenderer renderer,
                 @Value("${educhain.public-base-url:http://localhost:3000}") String publicBaseUrl) {
        this.templates = templates;
        this.batches = batches;
        this.holders = holders;
        this.credentials = credentials;
        this.outbox = outbox;
        this.peers = peers;
        this.renderer = renderer;
        this.publicBaseUrl = publicBaseUrl;
    }

    String verifyUrl(String code) {
        return publicBaseUrl + "/verify?code=" + code;
    }

    // ---------- Doc ----------

    @Transactional(readOnly = true)
    List<Map<String, Object>> list(CurrentUser u) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        List<IssuanceBatch> list = u.has(CurrentUser.ADMIN) ? batches.findAllByOrderByCreatedAtDesc()
                : batches.findByInstitutionCodeOrderByCreatedAtDesc(u.institutionCode());
        return list.stream().map(Views::batch).toList();
    }

    @Transactional(readOnly = true)
    Map<String, Object> detail(CurrentUser u, UUID id) {
        IssuanceBatch b = batchFor(u, id);
        Map<String, Object> m = Views.batch(b);
        m.put("credentials", credentials.findByBatchIdOrderBySerialNo(id).stream().map(Views::credential).toList());
        return m;
    }

    IssuanceBatch batchFor(CurrentUser u, UUID id) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        IssuanceBatch b = batches.findById(id).orElseThrow(() -> ApiException.notFound("Đợt cấp"));
        u.requireInstitution(b.institutionCode);
        return b;
    }

    Credential credentialFor(CurrentUser u, UUID id) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        Credential c = credentials.findById(id).orElseThrow(() -> ApiException.notFound("Văn bằng"));
        u.requireInstitution(c.institutionCode);
        return c;
    }

    // ---------- UC06: nhap danh sach ----------

    @Transactional
    Map<String, Object> importBatch(CurrentUser u, String templateCode, String decisionNo, LocalDate decisionDate,
                                    String filename, byte[] content) {
        u.require(CurrentUser.OFFICER);
        if (decisionNo == null || decisionNo.isBlank()) throw ApiException.badRequest("DECISION_REQUIRED", "Thiếu số quyết định công nhận tốt nghiệp");
        if (decisionDate == null || decisionDate.isAfter(LocalDate.now())) throw ApiException.badRequest("DECISION_DATE", "Ngày quyết định không hợp lệ");
        DegreeTemplate t = templates.findByInstitutionCodeAndCode(u.institutionCode(), templateCode)
                .filter(x -> x.active).orElseThrow(() -> ApiException.notFound("Mẫu văn bằng"));

        ImportParser.Result r = ImportParser.parse(filename, content);
        if (!r.ok()) throw new ImportFailedException(r.errors());

        // BR01: so hieu khong trung voi van bang da co cua CSDT
        Map<String, ImportParser.Row> bySerial = new HashMap<>();
        r.rows().forEach(row -> bySerial.put(row.serialNo(), row));
        List<ImportParser.RowError> dup = new ArrayList<>();
        for (Credential c : credentials.findByInstitutionCodeAndSerialNoIn(u.institutionCode(), bySerial.keySet())) {
            dup.add(new ImportParser.RowError(bySerial.get(c.serialNo).line(), "so_hieu", "Số hiệu " + c.serialNo + " đã tồn tại trong hệ thống"));
        }
        if (!dup.isEmpty()) throw new ImportFailedException(dup);

        IssuanceBatch b = new IssuanceBatch();
        b.institutionCode = u.institutionCode();
        b.template = t;
        b.decisionNo = decisionNo.trim();
        b.decisionDate = decisionDate;
        b.createdBy = u.username();
        b.total = r.rows().size();
        batches.save(b);

        Set<String> codes = new HashSet<>();
        for (ImportParser.Row row : r.rows()) {
            Holder h = holders.findByInstitutionCodeAndStudentCode(u.institutionCode(), row.studentCode()).orElseGet(Holder::new);
            h.institutionCode = u.institutionCode();
            h.studentCode = row.studentCode();
            h.fullName = row.fullName();
            h.dateOfBirth = row.dateOfBirth();
            if (row.email() != null) h.email = row.email();
            holders.save(h);

            Credential c = new Credential();
            c.batch = b;
            c.holder = h;
            c.institutionCode = u.institutionCode();
            c.fullName = row.fullName();
            c.dateOfBirth = row.dateOfBirth();
            c.major = row.major();
            c.classification = row.classification();
            c.graduationYear = row.graduationYear();
            c.serialNo = row.serialNo();
            c.registryNo = row.registryNo();
            c.verifyCode = newVerifyCode(codes);
            credentials.save(c);
        }
        outbox.audit("IMPORT_BATCH", u.username(), u.institutionCode(), "BATCH", b.id, b.total + " văn bằng, QĐ " + b.decisionNo);
        return Views.batch(b);
    }

    String newVerifyCode(Set<String> taken) {
        for (int i = 0; i < 20; i++) {
            String code = Hashing.verificationCode();
            if (taken.add(code) && !credentials.existsByVerifyCode(code)) return code;
        }
        throw new IllegalStateException("Không sinh được mã xác minh duy nhất");
    }

    // ---------- UC07: chinh sua, xem truoc ----------

    record CredentialEdit(String fullName, LocalDate dateOfBirth, String email, String major, String classification,
                          Integer graduationYear, String serialNo, String registryNo) {}

    @Transactional
    Map<String, Object> updateCredential(CurrentUser u, UUID id, CredentialEdit e) {
        u.require(CurrentUser.OFFICER);
        Credential c = credentialFor(u, id);
        requireEditable(c.batch);
        if (e.fullName() != null && !e.fullName().isBlank()) c.fullName = e.fullName().trim();
        if (e.dateOfBirth() != null) c.dateOfBirth = e.dateOfBirth();
        if (e.major() != null && !e.major().isBlank()) c.major = e.major().trim();
        if (e.classification() != null) {
            c.classification = ImportParser.CLASSIFICATIONS.stream()
                    .filter(x -> ImportParser.normalize(x).equals(ImportParser.normalize(e.classification())))
                    .findFirst().orElseThrow(() -> ApiException.badRequest("CLASSIFICATION", "Xếp loại không hợp lệ"));
        }
        if (e.graduationYear() != null) c.graduationYear = e.graduationYear();
        if (e.serialNo() != null && !e.serialNo().isBlank()) {
            String s = e.serialNo().trim().toUpperCase(Locale.ROOT);
            if (credentials.existsByInstitutionCodeAndSerialNoAndIdNot(c.institutionCode, s, c.id)) {
                throw ApiException.conflict("SERIAL_DUPLICATE", "Số hiệu đã tồn tại");
            }
            c.serialNo = s;
        }
        if (e.registryNo() != null && !e.registryNo().isBlank()) c.registryNo = e.registryNo().trim();
        if (e.email() != null) c.holder.email = e.email().isBlank() ? null : e.email().trim();
        outbox.audit("EDIT_CREDENTIAL", u.username(), u.institutionCode(), "CREDENTIAL", c.id, null);
        return Views.credential(c);
    }

    @Transactional
    void deleteCredential(CurrentUser u, UUID id) {
        u.require(CurrentUser.OFFICER);
        Credential c = credentialFor(u, id);
        requireEditable(c.batch);
        c.batch.total--;
        credentials.delete(c);
        outbox.audit("DELETE_CREDENTIAL", u.username(), u.institutionCode(), "CREDENTIAL", id, c.serialNo);
    }

    private static void requireEditable(IssuanceBatch b) {
        if (!Status.DRAFT.equals(b.status) && !Status.REJECTED.equals(b.status)) {
            throw ApiException.conflict("BATCH_LOCKED", "Đợt cấp đã trình duyệt, không thể chỉnh sửa");
        }
    }

    @Transactional(readOnly = true)
    byte[] preview(CurrentUser u, UUID id) throws java.io.IOException {
        Credential c = credentialFor(u, id);
        Peers.InstitutionInfo inst = peers.institution(c.institutionCode);
        return renderer.render(new PdfRenderer.Input(c, inst.name(), c.batch.template.degreeTitle, c.batch.decisionNo,
                verifyUrl(c.verifyCode), replacesSerial(c)), true);
    }

    /** So hieu van bang bi thay the, de in ghi chu tren van bang thay the (UC12). */
    String replacesSerial(Credential c) {
        return c.replacesId == null ? null : credentials.findById(c.replacesId).map(o -> o.serialNo).orElse(null);
    }

    // ---------- UC08, UC09: trinh duyet va phe duyet ----------

    @Transactional
    Map<String, Object> submit(CurrentUser u, UUID id) {
        u.require(CurrentUser.OFFICER);
        IssuanceBatch b = batchFor(u, id);
        requireEditable(b);
        if (b.total == 0) throw ApiException.badRequest("BATCH_EMPTY", "Đợt cấp không có văn bằng");
        b.status = Status.PENDING_APPROVAL;
        b.submittedAt = Instant.now();
        b.rejectReason = null;
        setCredentialStatus(b, Status.PENDING_APPROVAL);
        outbox.audit("SUBMIT_BATCH", u.username(), b.institutionCode, "BATCH", b.id, null);
        return Views.batch(b);
    }

    @Transactional
    Map<String, Object> decide(CurrentUser u, UUID id, boolean approve, String reason) {
        u.require(CurrentUser.SIGNER);
        IssuanceBatch b = batchFor(u, id);
        if (!Status.PENDING_APPROVAL.equals(b.status)) throw ApiException.conflict("BATCH_STATE", "Đợt cấp không ở trạng thái chờ duyệt");
        if (b.createdBy.equals(u.username())) {   // BR03: tach biet nguoi lap va nguoi duyet
            throw ApiException.forbidden("Người lập đợt cấp không được tự phê duyệt");
        }
        if (approve) {
            b.status = Status.APPROVED;
            b.approvedBy = u.username();
            b.approvedAt = Instant.now();
            setCredentialStatus(b, Status.APPROVED);
            outbox.add(Topics.BATCH_APPROVED, b.id.toString(),
                    new Events.BatchApproved(UUID.randomUUID(), b.id, b.institutionCode, u.username(), Instant.now()));
            outbox.audit("APPROVE_BATCH", u.username(), b.institutionCode, "BATCH", b.id, null);
        } else {
            if (reason == null || reason.trim().length() < 10) {
                throw ApiException.badRequest("REASON_REQUIRED", "Lý do từ chối tối thiểu 10 ký tự");
            }
            b.status = Status.REJECTED;
            b.rejectReason = reason.trim();
            setCredentialStatus(b, Status.DRAFT);
            outbox.audit("REJECT_BATCH", u.username(), b.institutionCode, "BATCH", b.id, b.rejectReason);
        }
        return Views.batch(b);
    }

    private void setCredentialStatus(IssuanceBatch b, String status) {
        credentials.findByBatchIdOrderBySerialNo(b.id).forEach(c -> c.status = status);
    }

    // ---------- UC10: phat hanh ----------

    /** Xac thuc OTP, kiem tra CSDT dang hoat dong (BR10) roi chuyen dot sang ISSUING; ky so chay bat dong bo. */
    @Transactional
    Map<String, Object> startIssue(CurrentUser u, UUID id, String otp) {
        u.require(CurrentUser.SIGNER);
        IssuanceBatch b = batchFor(u, id);
        if (!Status.APPROVED.equals(b.status)) throw ApiException.conflict("BATCH_STATE", "Chỉ phát hành đợt đã được phê duyệt (BR02)");
        peers.requireOtp(u.id(), otp);
        Peers.InstitutionInfo inst = peers.institution(b.institutionCode);
        if (!"ACTIVE".equals(inst.status())) throw ApiException.forbidden("Cơ sở đào tạo đang bị tạm ngừng, không thể phát hành (BR10)");
        b.status = Status.ISSUING;
        b.issuedBy = u.username();
        b.failureReason = null;
        outbox.audit("ISSUE_BATCH", u.username(), b.institutionCode, "BATCH", b.id, "Bắt đầu ký số " + b.total + " văn bằng");
        return Views.batch(b);
    }

    /** Thu lai dot FAILED (ky so hoac ghi so cai that bai) - UC10 luong 5b. */
    @Transactional
    Map<String, Object> retry(CurrentUser u, UUID id) {
        u.require(CurrentUser.SIGNER);
        IssuanceBatch b = batchFor(u, id);
        if (!Status.FAILED.equals(b.status)) throw ApiException.conflict("BATCH_STATE", "Chỉ thử lại đợt đang ở trạng thái lỗi");
        b.status = Status.ISSUING;
        b.failureReason = null;
        outbox.audit("RETRY_BATCH", u.username(), b.institutionCode, "BATCH", b.id, null);
        return Views.batch(b);
    }

    @Transactional(readOnly = true)
    Map<String, Object> stats(CurrentUser u) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        String inst = u.has(CurrentUser.ADMIN) ? null : u.institutionCode();
        Map<String, Long> byStatus = new TreeMap<>();
        for (Object[] row : credentials.countByStatus(inst)) byStatus.put((String) row[0], (Long) row[1]);
        List<IssuanceBatch> list = inst == null ? batches.findAllByOrderByCreatedAtDesc() : batches.findByInstitutionCodeOrderByCreatedAtDesc(inst);
        Map<String, Long> batchStatus = new TreeMap<>();
        list.forEach(b -> batchStatus.merge(b.status, 1L, Long::sum));
        return Map.of("credentialsByStatus", byStatus, "batchesByStatus", batchStatus,
                "recentBatches", list.stream().limit(5).map(Views::batch).toList());
    }
}
