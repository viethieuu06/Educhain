package vn.edu.actvn.educhain.institution;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.UUID;

/** Lich su chung thu cua CSDT - giu ca chung thu cu de kiem tra van bang da cap truoc khi doi khoa. */
@Entity
@Table(name = "institution_keys")
public class InstitutionKey {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;
    @Column(name = "certificate_pem", nullable = false, columnDefinition = "text")
    private String certificatePem;
    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;
    @Column(name = "valid_to")
    private LocalDate validTo;

    protected InstitutionKey() {}

    public InstitutionKey(UUID institutionId, String certificatePem, LocalDate validFrom) {
        this.institutionId = institutionId;
        this.certificatePem = certificatePem;
        this.validFrom = validFrom;
    }

    public UUID getId() { return id; }
    public UUID getInstitutionId() { return institutionId; }
    public String getCertificatePem() { return certificatePem; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }
}
