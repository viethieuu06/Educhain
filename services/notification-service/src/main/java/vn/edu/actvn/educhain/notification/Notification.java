package vn.edu.actvn.educhain.notification;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "notifications")
class Notification {
    @Id UUID id = UUID.randomUUID();
    @Column(name = "event_id") UUID eventId;
    String recipient;
    String subject;
    String body;
    String status = "PENDING";
    int attempts;
    @Column(name = "last_error") String lastError;
    @Column(name = "created_at") Instant createdAt = Instant.now();
    @Column(name = "sent_at") Instant sentAt;
}

interface NotificationRepository extends JpaRepository<Notification, UUID> {
    boolean existsByEventId(UUID eventId);
    List<Notification> findTop50ByStatusAndAttemptsLessThanOrderByCreatedAtAsc(String status, int attempts);
    List<Notification> findTop100ByRecipientOrderByCreatedAtDesc(String recipient);
}
