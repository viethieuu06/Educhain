package vn.edu.actvn.educhain.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.actvn.educhain.shared.events.Events;
import vn.edu.actvn.educhain.shared.events.Topics;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Bo sung so voi bao cao: khi van bang dau tien cua nguoi hoc duoc phat hanh,
 * tu dong tao tai khoan HOLDER (ten dang nhap = ma nguoi hoc) va gui email mat khau tam.
 */
@Component
public class HolderAccountListener {
    private static final Logger log = LoggerFactory.getLogger(HolderAccountListener.class);
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final KafkaTemplate<String, Object> kafka;
    private final String publicBaseUrl;

    public HolderAccountListener(UserRepository users, PasswordEncoder encoder, KafkaTemplate<String, Object> kafka,
                                 @Value("${educhain.public-base-url:http://localhost:3000}") String publicBaseUrl) {
        this.users = users;
        this.encoder = encoder;
        this.kafka = kafka;
        this.publicBaseUrl = publicBaseUrl;
    }

    @KafkaListener(topics = Topics.CREDENTIAL_ISSUED)
    @Transactional
    public void onIssued(Events.CredentialIssued e) {
        if (users.existsByUsername(e.studentCode())) return;   // luy dang
        String temp = Hashing.randomToken(9);
        User u = new User(e.studentCode(), encoder.encode(temp), e.holderName(), e.holderEmail(), e.institutionCode(), Set.of(CurrentUser.HOLDER));
        u.setMustChangePassword(true);
        users.save(u);
        log.info("Da tao tai khoan nguoi hoc {}", e.studentCode());
        if (e.holderEmail() != null) {
            String body = "Chào " + e.holderName() + ",\n\nVăn bằng của bạn đã được phát hành trên EduChain.\n"
                    + "Đăng nhập ví văn bằng tại " + publicBaseUrl + "/login\n"
                    + "Tên đăng nhập: " + e.studentCode() + "\nMật khẩu tạm: " + temp + "\n\n"
                    + "Vui lòng đổi mật khẩu ở lần đăng nhập đầu tiên.";
            kafka.send(Topics.NOTIFICATION_REQUESTED, e.studentCode(),
                    new Events.NotificationRequested(UUID.randomUUID(), e.holderEmail(), "[EduChain] Tài khoản ví văn bằng", body, Instant.now()));
        }
    }
}
