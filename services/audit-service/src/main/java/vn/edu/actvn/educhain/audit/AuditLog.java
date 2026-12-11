package vn.edu.actvn.educhain.audit;

import jakarta.persistence.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

@Entity
@Table(name = "audit_logs")
class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String topic;
    String service;
    String action;
    String actor;
    @Column(name = "institution_code") String institutionCode;
    @Column(name = "object_type") String objectType;
    @Column(name = "object_id") String objectId;
    String detail;
    String payload;
    @Column(name = "created_at") Instant createdAt;
    @Column(name = "prev_hash") String prevHash;
    @Column(name = "entry_hash") String entryHash;

    /** Noi dung dua vao ham bam cua chuoi nhat ky. */
    String canonical() {
        return String.join("|", prevHash, topic, nz(service), action, nz(actor), nz(institutionCode), nz(objectType),
                nz(objectId), nz(detail), payload, createdAt.toString());
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}

interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Optional<AuditLog> findTopByOrderByIdDesc();

    @Query("""
            select a from AuditLog a
            where (:inst is null or a.institutionCode = :inst)
              and (:action is null or a.action = :action)
              and (:actor is null or a.actor = :actor)
              and a.createdAt >= :from and a.createdAt < :to
            order by a.id desc""")
    Page<AuditLog> search(String inst, String action, String actor, Instant from, Instant to, Pageable page);

    @Query("select a from AuditLog a order by a.id asc")
    Stream<AuditLog> streamAll();
}
