package vn.edu.actvn.educhain.credential;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Credential Service: mau van bang, dot cap, van bang, thu hoi, dinh chinh (UC04-UC08, UC12, UC17). */
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class CredentialApplication {
    public static void main(String[] args) {
        SpringApplication.run(CredentialApplication.class, args);
    }
}
