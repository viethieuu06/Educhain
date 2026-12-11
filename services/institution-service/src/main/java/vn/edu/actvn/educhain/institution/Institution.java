package vn.edu.actvn.educhain.institution;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "institutions")
public class Institution {
    public static final String PENDING = "PENDING", NEED_MORE_INFO = "NEED_MORE_INFO", ACTIVE = "ACTIVE", SUSPENDED = "SUSPENDED";

    @Id
    private UUID id = UUID.randomUUID();
    @Column(nullable = false, unique = true, length = 20)
    private String code;
    @Column(nullable = false, length = 200)
    private String name;
    @Column(name = "msp_id", unique = true, length = 50)
    private String mspId;
    @Column(name = "representative", length = 100)
    private String representative;
    @Column(name = "contact_email", length = 100)
    private String contactEmail;
    @Column(name = "establishment_decision", length = 100)
    private String establishmentDecision;
    @Column(nullable = false, length = 20)
    private String status = PENDING;
    @Column(name = "review_note")
    private String reviewNote;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Institution() {}

    public Institution(String code, String name, String mspId, String representative, String contactEmail, String decision) {
        this.code = code;
        this.name = name;
        this.mspId = mspId;
        this.representative = representative;
        this.contactEmail = contactEmail;
        this.establishmentDecision = decision;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getMspId() { return mspId; }
    public void setMspId(String mspId) { this.mspId = mspId; }
    public String getRepresentative() { return representative; }
    public String getContactEmail() { return contactEmail; }
    public String getEstablishmentDecision() { return establishmentDecision; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public Instant getCreatedAt() { return createdAt; }
}
