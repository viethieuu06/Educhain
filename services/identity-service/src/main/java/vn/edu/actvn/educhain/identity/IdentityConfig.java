package vn.edu.actvn.educhain.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.edu.actvn.educhain.shared.security.CurrentUser;

import java.util.Set;

@Configuration
public class IdentityConfig {
    private static final Logger log = LoggerFactory.getLogger(IdentityConfig.class);

    /** Mat khau bam bang bcrypt (dac ta UC01). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Tai khoan mau cho moi truong chay thu. Tat bang educhain.demo.seed=false. */
    @Bean
    public CommandLineRunner seedUsers(UserRepository users, PasswordEncoder enc,
                                       @Value("${educhain.demo.seed:true}") boolean seed,
                                       @Value("${educhain.demo.signer-totp-secret:JBSWY3DPEHPK3PXP}") String signerSecret) {
        return args -> {
            if (!seed || users.count() > 0) return;
            users.save(new User("admin", enc.encode("Admin@123"), "Quản trị hệ thống", "admin@educhain.local", null, Set.of(CurrentUser.ADMIN)));
            users.save(new User("canbo.hvm", enc.encode("Canbo@123"), "Nguyễn Thị Cán Bộ", "canbo@actvn.edu.vn", "HVM", Set.of(CurrentUser.OFFICER)));
            User signer = new User("lanhdao.hvm", enc.encode("Lanhdao@123"), "Trần Văn Lãnh Đạo", "lanhdao@actvn.edu.vn", "HVM", Set.of(CurrentUser.SIGNER));
            signer.setTotpSecret(signerSecret);
            users.save(signer);
            log.info("Da tao tai khoan mau: admin/Admin@123, canbo.hvm/Canbo@123, lanhdao.hvm/Lanhdao@123 (TOTP secret {})", signerSecret);
        };
    }
}
