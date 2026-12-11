package vn.edu.actvn.educhain.credential;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** UC11 - Thu hoi van bang: can bo de nghi kem ly do va so quyet dinh (BR07), lanh dao duyet bang OTP, ghi so cai dong bo (BR06, BR08). */
@Service
class RevocationService {
    static final Set<String> REASONS = Set.of("FRAUD", "ERROR", "DISCIPLINE", "OTHER");
    private final RevocationRepository revocations;
    private final CredentialRepository credentials;
    private final BatchService batchService;
    private final Peers peers;
    private final Outbox outbox;

    RevocationService(RevocationRepository revocations, CredentialRepository credentials, BatchService batchService,
                      Peers peers, Outbox outbox) {
        this.revocations = revocations;
        this.credentials = credentials;
        this.batchService = batchService;
        this.peers = peers;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    List<Map<String, Object>> list(CurrentUser u) {
        u.require(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER);
        return revocations.list(u.has(CurrentUser.ADMIN) ? null : u.institutionCode()).stream().map(Views::revocation).toList();
    }

    @Transactional
    Map<String, Object> request(CurrentUser u, UUID credentialId, String reasonCode, String reasonText, String decisionNo) {
        u.require(CurrentUser.OFFICER);
        Credential c = batchService.credentialFor(u, credentialId);
        if (!REASONS.contains(reasonCode)) throw ApiException.badRequest("REASON_CODE", "Mã lý do phải là một trong " + REASONS);
        if (reasonText == null || reasonText.trim().length() < 10) throw ApiException.badRequest("REASON_REQUIRED", "Mô tả lý do tối thiểu 10 ký tự");
        if (decisionNo == null || decisionNo.isBlank()) throw ApiException.badRequest("DECISION_REQUIRED", "Thiếu số quyết định thu hồi (BR07)");
        if (!Status.ISSUED.equals(c.status)) throw ApiException.conflict("CREDENTIAL_STATE", "Chỉ thu hồi được văn bằng đang hiệu lực (BR08)");
        if (revocations.existsByCredentialIdAndStatus(c.id, Status.REQUESTED)) {
            throw ApiException.conflict("ALREADY_REQUESTED", "Văn bằng đã có đề nghị thu hồi đang chờ duyệt");
        }
        RevocationRequest r = new RevocationRequest();
        r.credential = c;
        r.reasonCode = reasonCode;
        r.reasonText = reasonText.trim();
        r.decisionNo = decisionNo.trim();
        r.requestedBy = u.username();
        revocations.save(r);
        outbox.audit("REQUEST_REVOCATION", u.username(), c.institutionCode, "CREDENTIAL", c.id, reasonCode + ", QĐ " + r.decisionNo + ": " + r.reasonText);
        return Views.revocation(r);
    }

    @Transactional
    Map<String, Object> decide(CurrentUser u, UUID id, boolean approve, String otp, String rejectReason) {
        u.require(CurrentUser.SIGNER);
        RevocationRequest r = revocations.findById(id).orElseThrow(() -> ApiException.notFound("Đề nghị thu hồi"));
        Credential c = r.credential;
        u.requireInstitution(c.institutionCode);
        if (!Status.REQUESTED.equals(r.status)) throw ApiException.conflict("REQUEST_STATE", "Đề nghị đã được xử lý");
        if (r.requestedBy.equals(u.username())) throw ApiException.forbidden("Người đề nghị không được tự phê duyệt (BR03)");
        r.decidedBy = u.username();
        r.decidedAt = Instant.now();
        if (!approve) {
            if (rejectReason == null || rejectReason.trim().length() < 10) throw ApiException.badRequest("REASON_REQUIRED", "Lý do từ chối tối thiểu 10 ký tự");
            r.status = Status.REJECTED;
            r.rejectReason = rejectReason.trim();
            outbox.audit("REJECT_REVOCATION", u.username(), c.institutionCode, "CREDENTIAL", c.id, r.rejectReason);
            return Views.revocation(r);
        }
        peers.requireOtp(u.id(), otp);
        if (!Status.ISSUED.equals(c.status)) throw ApiException.conflict("CREDENTIAL_STATE", "Văn bằng không còn hiệu lực");
        Peers.InstitutionInfo inst = peers.institution(c.institutionCode);
        // Ghi so cai truoc; neu that bai, ngoai le lam rollback va trang thai giu nguyen (UC11 luong 4a)
        Peers.TxResult tx = peers.ledgerRevoke(c.sha256Hash, r.reasonCode, inst.mspId());
        r.status = Status.APPROVED;
        r.txId = tx.txId();
        c.status = Status.REVOKED;
        c.revokedAt = Instant.now();
        c.revokeReason = r.reasonCode;
        outbox.add(Topics.CREDENTIAL_REVOKED, c.id.toString(), new Events.CredentialRevoked(UUID.randomUUID(), c.id,
                c.sha256Hash, c.institutionCode, r.reasonCode, c.holder.email, Instant.now()));
        if (c.holder.email != null) {
            outbox.add(Topics.NOTIFICATION_REQUESTED, c.id.toString(), new Events.NotificationRequested(UUID.randomUUID(),
                    c.holder.email, "[EduChain] Thông báo thu hồi văn bằng",
                    "Chào " + c.fullName + ",\n\nVăn bằng số hiệu " + c.serialNo + " đã bị " + inst.name()
                            + " thu hồi theo quyết định số " + r.decisionNo + ".\nLý do: " + r.reasonText + "\nMọi thắc mắc vui lòng liên hệ cơ sở đào tạo.\n",
                    Instant.now()));
        }
        outbox.audit("REVOKE_CREDENTIAL", u.username(), c.institutionCode, "CREDENTIAL", c.id, "tx " + tx.txId());
        return Views.revocation(r);
    }
}
