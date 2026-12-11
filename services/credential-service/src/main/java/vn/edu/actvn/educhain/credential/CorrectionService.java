package vn.edu.actvn.educhain.credential;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/**
 * UC15, UC12 - Yeu cau chinh sua va cap lai: nguoi hoc gui tu vi (qua Wallet Service); can bo chap nhan thi tao dot cap moi
 * gom mot van bang thay the (replacesId) va di lai quy trinh duyet - ky - ghi so cai.
 */
@Service
class CorrectionService {
    static final Set<String> FIELDS = Set.of("fullName", "dateOfBirth", "major", "classification");
    private final CorrectionRepository corrections;
    private final CredentialRepository credentials;
    private final BatchRepository batches;
    private final BatchService batchService;
    private final Outbox outbox;

    CorrectionService(CorrectionRepository corrections, CredentialRepository credentials, BatchRepository batches,
                      BatchService batchService, Outbox outbox) {
        this.corrections = corrections;
        this.credentials = credentials;
        this.batches = batches;
        this.batchService = batchService;
        this.outbox = outbox;
    }

    record NewCorrection(UUID credentialId, String username, String institutionCode, String fieldName,
                         String requestedValue, String explanation) {}

    @Transactional
    Map<String, Object> create(NewCorrection n) {
        Credential c = credentials.findById(n.credentialId()).orElseThrow(() -> ApiException.notFound("Văn bằng"));
        if (!c.holder.studentCode.equals(n.username()) || !c.institutionCode.equals(n.institutionCode())) {
            throw ApiException.forbidden("Văn bằng không thuộc về bạn");
        }
        if (!Status.ISSUED.equals(c.status)) throw ApiException.conflict("CREDENTIAL_STATE", "Chỉ yêu cầu đính chính văn bằng đang hiệu lực");
        if (!FIELDS.contains(n.fieldName())) throw ApiException.badRequest("FIELD", "Trường đính chính phải là một trong " + FIELDS);
        if (n.requestedValue() == null || n.requestedValue().isBlank()) throw ApiException.badRequest("VALUE", "Thiếu giá trị đề nghị");
        if (n.explanation() == null || n.explanation().trim().length() < 10) throw ApiException.badRequest("EXPLANATION", "Giải trình tối thiểu 10 ký tự");
        if ("dateOfBirth".equals(n.fieldName()) && ImportParser.parseDate(n.requestedValue().trim()) == null) {
            throw ApiException.badRequest("VALUE", "Ngày sinh phải có dạng dd/MM/yyyy");
        }
        if (corrections.existsByCredentialIdAndStatus(c.id, Status.REQUESTED)) {
            throw ApiException.conflict("ALREADY_REQUESTED", "Văn bằng đã có yêu cầu đính chính đang chờ xử lý");
        }
        CorrectionRequest r = new CorrectionRequest();
        r.credential = c;
        r.requestedBy = n.username();
        r.fieldName = n.fieldName();
        r.currentValue = currentValue(c, n.fieldName());
        r.requestedValue = n.requestedValue().trim();
        r.explanation = n.explanation().trim();
        corrections.save(r);
        outbox.audit("REQUEST_CORRECTION", n.username(), c.institutionCode, "CREDENTIAL", c.id, r.fieldName + " -> " + r.requestedValue);
        return Views.correction(r);
    }

    private static String currentValue(Credential c, String field) {
        return switch (field) {
            case "fullName" -> c.fullName;
            case "dateOfBirth" -> c.dateOfBirth.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            case "major" -> c.major;
            default -> c.classification;
        };
    }

    @Transactional(readOnly = true)
    List<Map<String, Object>> forHolder(String username) {
        return corrections.findByRequestedByOrderByCreatedAtDesc(username).stream().map(Views::correction).toList();
    }

    @Transactional(readOnly = true)
    List<Map<String, Object>> list(CurrentUser u) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        return corrections.list(u.has(CurrentUser.ADMIN) ? null : u.institutionCode()).stream().map(Views::correction).toList();
    }

    /** Chap nhan: tao dot cap DRAFT chua 1 van bang thay the; can bo nhap so hieu moi. */
    @Transactional
    Map<String, Object> accept(CurrentUser u, UUID id, String newSerialNo, String newRegistryNo, String note) {
        u.require(CurrentUser.OFFICER);
        CorrectionRequest r = corrections.findById(id).orElseThrow(() -> ApiException.notFound("Yêu cầu đính chính"));
        Credential old = r.credential;
        u.requireInstitution(old.institutionCode);
        if (!Status.REQUESTED.equals(r.status)) throw ApiException.conflict("REQUEST_STATE", "Yêu cầu đã được xử lý");
        if (newSerialNo == null || newSerialNo.isBlank() || newRegistryNo == null || newRegistryNo.isBlank()) {
            throw ApiException.badRequest("SERIAL_REQUIRED", "Cần nhập số hiệu và số vào sổ cho văn bằng thay thế");
        }
        String serial = newSerialNo.trim().toUpperCase(Locale.ROOT);
        if (credentials.existsByInstitutionCodeAndSerialNoIn(old.institutionCode, List.of(serial))) {
            throw ApiException.conflict("SERIAL_DUPLICATE", "Số hiệu đã tồn tại");
        }
        IssuanceBatch nb = new IssuanceBatch();
        nb.institutionCode = old.institutionCode;
        nb.template = old.batch.template;
        nb.decisionNo = old.batch.decisionNo;
        nb.decisionDate = old.batch.decisionDate;
        nb.createdBy = u.username();
        nb.total = 1;
        nb.replacesCredentialId = old.id;
        batches.save(nb);

        Credential c = new Credential();
        c.batch = nb;
        c.holder = old.holder;
        c.institutionCode = old.institutionCode;
        c.fullName = old.fullName;
        c.dateOfBirth = old.dateOfBirth;
        c.major = old.major;
        c.classification = old.classification;
        c.graduationYear = old.graduationYear;
        c.serialNo = serial;
        c.registryNo = newRegistryNo.trim();
        c.replacesId = old.id;
        c.verifyCode = batchService.newVerifyCode(new HashSet<>());
        String v = r.requestedValue;
        switch (r.fieldName) {
            case "fullName" -> {
                c.fullName = v;
                old.holder.fullName = v;
            }
            case "dateOfBirth" -> {
                LocalDate d = ImportParser.parseDate(v);
                c.dateOfBirth = d;
                old.holder.dateOfBirth = d;
            }
            case "major" -> c.major = v;
            default -> c.classification = v;
        }
        credentials.save(c);

        r.status = "ACCEPTED";
        r.handledBy = u.username();
        r.handledAt = Instant.now();
        r.note = note;
        r.newBatchId = nb.id;
        notifyHolder(r, "Yêu cầu đính chính của bạn đã được chấp nhận. Văn bằng thay thế đang được trình phê duyệt và phát hành.");
        outbox.audit("ACCEPT_CORRECTION", u.username(), old.institutionCode, "CREDENTIAL", old.id, "Đợt cấp mới " + nb.id);
        return Views.correction(r);
    }

    @Transactional
    Map<String, Object> reject(CurrentUser u, UUID id, String note) {
        u.require(CurrentUser.OFFICER);
        CorrectionRequest r = corrections.findById(id).orElseThrow(() -> ApiException.notFound("Yêu cầu đính chính"));
        u.requireInstitution(r.credential.institutionCode);
        if (!Status.REQUESTED.equals(r.status)) throw ApiException.conflict("REQUEST_STATE", "Yêu cầu đã được xử lý");
        if (note == null || note.trim().length() < 10) throw ApiException.badRequest("REASON_REQUIRED", "Lý do từ chối tối thiểu 10 ký tự");
        r.status = Status.REJECTED;
        r.handledBy = u.username();
        r.handledAt = Instant.now();
        r.note = note.trim();
        notifyHolder(r, "Yêu cầu đính chính của bạn bị từ chối. Lý do: " + r.note);
        outbox.audit("REJECT_CORRECTION", u.username(), r.credential.institutionCode, "CREDENTIAL", r.credential.id, r.note);
        return Views.correction(r);
    }

    private void notifyHolder(CorrectionRequest r, String message) {
        String email = r.credential.holder.email;
        if (email == null) return;
        outbox.add(Topics.NOTIFICATION_REQUESTED, r.id.toString(), new Events.NotificationRequested(UUID.randomUUID(), email,
                "[EduChain] Kết quả yêu cầu đính chính văn bằng", "Chào " + r.credential.fullName + ",\n\n" + message + "\n",
                Instant.now()));
    }
}
