package vn.edu.actvn.educhain.signing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Signing Service: ky so tep PDF van bang theo dinh dang PAdES (muc 5.3.2).
 * Khoa bi mat khong bao gio roi khoi KeyProvider (NFR04). Ban nay dung kho khoa PKCS#12 tren dia;
 * co the thay bang Vault Transit / HSM bang cach cai dat KeyProvider khac.
 */
@SpringBootApplication
public class SigningApplication {
    public static void main(String[] args) {
        SpringApplication.run(SigningApplication.class, args);
    }
}
