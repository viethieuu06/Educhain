package vn.edu.actvn.educhain.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;

import java.time.Instant;

@Component
class Mailer {
    static final int MAX_ATTEMPTS = 5;
    private static final Logger log = LoggerFactory.getLogger(Mailer.class);
    private final NotificationRepository repo;
    private final JavaMailSender mail;
    private final String from;

    Mailer(NotificationRepository repo, JavaMailSender mail, @Value("${educhain.mail.from:EduChain <no-reply@educhain.local>}") String from) {
        this.repo = repo;
        this.mail = mail;
        this.from = from;
    }

    @KafkaListener(topics = Topics.NOTIFICATION_REQUESTED)
    @Transactional
    public void onRequested(Events.NotificationRequested e) {
        if (e.to() == null || repo.existsByEventId(e.eventId())) return;   // luy dang
        Notification n = new Notification();
        n.eventId = e.eventId();
        n.recipient = e.to();
        n.subject = e.subject();
        n.body = e.body();
        repo.save(n);
        send(n);
    }

    /** Thu gui lai thu loi (SMTP tam ngung) moi phut, toi da 5 lan. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void retry() {
        repo.findTop50ByStatusAndAttemptsLessThanOrderByCreatedAtAsc("FAILED", MAX_ATTEMPTS).forEach(this::send);
    }

    void send(Notification n) {
        n.attempts++;
        try {
            SimpleMailMessage m = new SimpleMailMessage();
            m.setFrom(from);
            m.setTo(n.recipient);
            m.setSubject(n.subject);
            m.setText(n.body + "\n--\nEduChain - Hệ thống xác minh văn bằng điện tử\n(Email tự động, vui lòng không trả lời)");
            mail.send(m);
            n.status = "SENT";
            n.sentAt = Instant.now();
            n.lastError = null;
        } catch (Exception ex) {
            n.status = "FAILED";
            n.lastError = ex.getMessage();
            log.warn("Gui email toi {} that bai (lan {}): {}", n.recipient, n.attempts, ex.getMessage());
        }
    }
}
