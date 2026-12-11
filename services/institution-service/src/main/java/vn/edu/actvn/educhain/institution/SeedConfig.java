package vn.edu.actvn.educhain.institution;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** CSDT mau cho moi truong chay thu. Khoa ky duoc tao khi co yeu cau dau tien (Signing Service co the khoi dong sau). */
@Configuration
public class SeedConfig {
    @Bean
    CommandLineRunner seedInstitution(InstitutionRepository repo, @Value("${educhain.demo.seed:true}") boolean seed) {
        return args -> {
            if (!seed || repo.existsByCode("HVM")) return;
            Institution i = new Institution("HVM", "Học viện Kỹ thuật mật mã", "Org1MSP", "Giám đốc Học viện",
                    "daotao@actvn.edu.vn", "Quyết định thành lập (dữ liệu mẫu)");
            i.setStatus(Institution.ACTIVE);
            repo.save(i);
        };
    }
}
