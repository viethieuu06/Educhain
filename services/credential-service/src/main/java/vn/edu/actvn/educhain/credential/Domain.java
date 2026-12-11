package vn.edu.actvn.educhain.credential;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Trang thai (muc 3.4.3 - so do trang thai van bang va dot cap). */
final class Status {
    private Status() {}

    // Dot cap
    static final String DRAFT = "DRAFT";
    static final String PENDING_APPROVAL = "PENDING_APPROVAL";
    static final String APPROVED = "APPROVED";
    static final String REJECTED = "REJECTED";
    static final String ISSUING = "ISSUING";
    static final String ISSUED = "ISSUED";
    static final String FAILED = "FAILED";
    // Van bang (them)
    static final String PENDING_CHAIN = "PENDING_CHAIN";
    static final String REVOKED = "REVOKED";
    static final String REPLACED = "REPLACED";
    // Yeu cau thu hoi / dinh chinh
    static final String REQUESTED = "REQUESTED";
}

@Entity
@Table(name = "degree_templates")
class DegreeTemplate {
    @Id UUID id = UUID.randomUUID();
    @Column(name = "institution_code") String institutionCode;
    String code;
    String name;
    @Column(name = "degree_title") String degreeTitle;
    boolean active = true;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

@Entity
@Table(name = "issuance_batches")
class IssuanceBatch {
    @Id UUID id = UUID.randomUUID();
    @Column(name = "institution_code") String institutionCode;
    @ManyToOne(optional = false) @JoinColumn(name = "template_id") DegreeTemplate template;
    @Column(name = "decision_no") String decisionNo;
    @Column(name = "decision_date") LocalDate decisionDate;
    String status = Status.DRAFT;
    int total;
    @Column(name = "signed_count") int signedCount;
    @Column(name = "created_by") String createdBy;
    @Column(name = "submitted_at") Instant submittedAt;
    @Column(name = "approved_by") String approvedBy;
    @Column(name = "approved_at") Instant approvedAt;
    @Column(name = "reject_reason") String rejectReason;
    @Column(name = "issued_by") String issuedBy;
    @Column(name = "merkle_root") String merkleRoot;
    @Column(name = "tx_ids") String txIds;
    @Column(name = "block_no") Long blockNo;
    @Column(name = "failure_reason") String failureReason;
    @Column(name = "issued_at") Instant issuedAt;
    @Column(name = "replaces_credential_id") UUID replacesCredentialId;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

@Entity
@Table(name = "holders")
class Holder {
    @Id UUID id = UUID.randomUUID();
    @Column(name = "institution_code") String institutionCode;
    @Column(name = "student_code") String studentCode;
    @Column(name = "full_name") String fullName;
    @Column(name = "date_of_birth") LocalDate dateOfBirth;
    String email;
}

@Entity
@Table(name = "credentials")
class Credential {
    @Id UUID id = UUID.randomUUID();
    @ManyToOne(optional = false) @JoinColumn(name = "batch_id") IssuanceBatch batch;   // EAGER: lop truy cap truc tiep truong, khong qua proxy
    @ManyToOne(optional = false) @JoinColumn(name = "holder_id") Holder holder;
    @Column(name = "institution_code") String institutionCode;
    @Column(name = "full_name") String fullName;
    @Column(name = "date_of_birth") LocalDate dateOfBirth;
    String major;
    String classification;
    @Column(name = "graduation_year") int graduationYear;
    @Column(name = "serial_no") String serialNo;
    @Column(name = "registry_no") String registryNo;
    @Column(name = "verify_code") String verifyCode;
    @Column(name = "file_id") String fileId;
    @Column(name = "sha256_hash") String sha256Hash;
    String status = Status.DRAFT;
    @Column(name = "tx_id") String txId;
    @Column(name = "issued_at") Instant issuedAt;
    @Column(name = "replaces_id") UUID replacesId;
    @Column(name = "replaced_by_id") UUID replacedById;
    @Column(name = "revoked_at") Instant revokedAt;
    @Column(name = "revoke_reason") String revokeReason;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

@Entity
@Table(name = "revocation_requests")
class RevocationRequest {
    @Id UUID id = UUID.randomUUID();
    @ManyToOne(optional = false) @JoinColumn(name = "credential_id") Credential credential;
    @Column(name = "reason_code") String reasonCode;
    @Column(name = "reason_text") String reasonText;
    @Column(name = "decision_no") String decisionNo;
    String status = Status.REQUESTED;
    @Column(name = "requested_by") String requestedBy;
    @Column(name = "decided_by") String decidedBy;
    @Column(name = "decided_at") Instant decidedAt;
    @Column(name = "reject_reason") String rejectReason;
    @Column(name = "tx_id") String txId;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

@Entity
@Table(name = "correction_requests")
class CorrectionRequest {
    @Id UUID id = UUID.randomUUID();
    @ManyToOne(optional = false) @JoinColumn(name = "credential_id") Credential credential;
    @Column(name = "requested_by") String requestedBy;
    @Column(name = "field_name") String fieldName;
    @Column(name = "current_value") String currentValue;
    @Column(name = "requested_value") String requestedValue;
    String explanation;
    String status = Status.REQUESTED;
    @Column(name = "handled_by") String handledBy;
    @Column(name = "handled_at") Instant handledAt;
    String note;
    @Column(name = "new_batch_id") UUID newBatchId;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

@Entity
@Table(name = "outbox_events")
class OutboxEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String topic;
    @Column(name = "msg_key") String key;
    @Column(name = "event_type") String eventType;
    String payload;
    @Column(name = "created_at") Instant createdAt = Instant.now();
    @Column(name = "published_at") Instant publishedAt;
}

@Entity
@Table(name = "processed_events")
class ProcessedEvent {
    @Id @Column(name = "event_id") UUID eventId;
    @Column(name = "processed_at") Instant processedAt = Instant.now();

    protected ProcessedEvent() {}

    ProcessedEvent(UUID id) { this.eventId = id; }
}
