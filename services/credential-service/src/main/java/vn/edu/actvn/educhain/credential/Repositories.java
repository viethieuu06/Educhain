package vn.edu.actvn.educhain.credential;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface TemplateRepository extends JpaRepository<DegreeTemplate, UUID> {
    List<DegreeTemplate> findByInstitutionCodeAndActiveTrueOrderByCode(String inst);
    Optional<DegreeTemplate> findByInstitutionCodeAndCode(String inst, String code);
}

interface BatchRepository extends JpaRepository<IssuanceBatch, UUID> {
    List<IssuanceBatch> findByInstitutionCodeOrderByCreatedAtDesc(String inst);
    List<IssuanceBatch> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Query("update IssuanceBatch b set b.signedCount = b.signedCount + 1 where b.id = ?1")
    void incrementSigned(UUID id);
}

interface HolderRepository extends JpaRepository<Holder, UUID> {
    Optional<Holder> findByInstitutionCodeAndStudentCode(String inst, String studentCode);
}

interface CredentialRepository extends JpaRepository<Credential, UUID> {
    List<Credential> findByBatchIdOrderBySerialNo(UUID batchId);
    Optional<Credential> findBySha256Hash(String hash);
    Optional<Credential> findByVerifyCode(String code);
    boolean existsByVerifyCode(String code);
    boolean existsByInstitutionCodeAndSerialNoIn(String inst, Collection<String> serials);
    List<Credential> findByInstitutionCodeAndSerialNoIn(String inst, Collection<String> serials);
    boolean existsByInstitutionCodeAndSerialNoAndIdNot(String inst, String serial, UUID id);

    @Query("select c from Credential c where c.holder.institutionCode = ?1 and c.holder.studentCode = ?2 and c.status in ('ISSUED','REVOKED','REPLACED') order by c.issuedAt desc")
    List<Credential> findIssuedForHolder(String inst, String studentCode);

    @Query("""
            select c from Credential c where c.status in ('ISSUED','REVOKED','REPLACED')
              and (?1 is null or c.institutionCode = ?1)
              and (lower(c.fullName) like lower(concat('%', ?2, '%')) or c.serialNo like concat('%', ?2, '%')
                   or c.verifyCode = upper(?2) or c.holder.studentCode = ?2)
            order by c.issuedAt desc""")
    List<Credential> search(String inst, String q, Pageable page);

    @Query("select c.status, count(c) from Credential c where (?1 is null or c.institutionCode = ?1) group by c.status")
    List<Object[]> countByStatus(String inst);
}

interface RevocationRepository extends JpaRepository<RevocationRequest, UUID> {
    @Query("select r from RevocationRequest r where (?1 is null or r.credential.institutionCode = ?1) order by r.createdAt desc")
    List<RevocationRequest> list(String inst);
    boolean existsByCredentialIdAndStatus(UUID credentialId, String status);
}

interface CorrectionRepository extends JpaRepository<CorrectionRequest, UUID> {
    @Query("select r from CorrectionRequest r where (?1 is null or r.credential.institutionCode = ?1) order by r.createdAt desc")
    List<CorrectionRequest> list(String inst);
    List<CorrectionRequest> findByRequestedByOrderByCreatedAtDesc(String username);
    boolean existsByCredentialIdAndStatus(UUID credentialId, String status);
}

interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByIdAsc();
}

interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
