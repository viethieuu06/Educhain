package vn.edu.actvn.educhain.verification;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Khach hang API xac minh hang loat (UC04, UC18) - chi luu SHA-256 cua khoa. */
@Entity
@Table(name = "api_clients")
class ApiClient {
    @Id UUID id = UUID.randomUUID();
    String name;
    @Column(name = "contact_email") String contactEmail;
    @Column(name = "key_prefix") String keyPrefix;
    @Column(name = "key_hash") String keyHash;
    boolean active = true;
    @Column(name = "daily_limit") int dailyLimit;
    @Column(name = "used_today") int usedToday;
    @Column(name = "usage_date") LocalDate usageDate;
    @Column(name = "created_by") String createdBy;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

/** Nhat ky xac minh (NFR - truy vet; dung cho thong ke UC20). */
@Entity
@Table(name = "verification_logs")
class VerificationLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String channel;
    String result;
    @Column(name = "credential_id") UUID credentialId;
    @Column(name = "institution_code") String institutionCode;
    @Column(name = "api_client_id") UUID apiClientId;
    @Column(name = "client_ip_hash") String clientIpHash;
    @Column(name = "created_at") Instant createdAt = Instant.now();
}

interface ApiClientRepository extends JpaRepository<ApiClient, UUID> {
    Optional<ApiClient> findByKeyHash(String hash);
    List<ApiClient> findAllByOrderByCreatedAtDesc();
}

interface VerificationLogRepository extends JpaRepository<VerificationLog, Long> {
    @Query("select l.result, l.channel, count(l) from VerificationLog l where l.createdAt >= ?1 and (?2 is null or l.institutionCode = ?2) group by l.result, l.channel")
    List<Object[]> summary(Instant since, String inst);

    @Query(value = "select date(created_at) d, count(*) from verification_logs where created_at >= ?1 and (cast(?2 as varchar) is null or institution_code = ?2) group by d order by d", nativeQuery = true)
    List<Object[]> perDay(Instant since, String inst);
}
