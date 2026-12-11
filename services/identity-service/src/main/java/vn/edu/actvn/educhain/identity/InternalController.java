package vn.edu.actvn.educhain.identity;

import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Endpoint noi bo: Credential Service kiem tra OTP truoc khi ky, thu hoi (UC10, UC11). */
@RestController
@RequestMapping("/internal")
public class InternalController {
    private final UserRepository users;

    public InternalController(UserRepository users) {
        this.users = users;
    }

    public record OtpCheck(UUID userId, String code) {}

    /** Moi ma OTP chi hop le mot lan; sai ma tinh vao so lan that bai (khoa tai khoan sau 5 lan). */
    @PostMapping("/otp/verify")
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Boolean> verify(@RequestBody OtpCheck req) {
        Instant now = Instant.now();
        boolean ok = users.findById(req.userId())
                .map(u -> !u.isLocked(now) && u.getTotpSecret() != null && u.consumeOtp(req.code(), now))
                .orElse(false);
        return Map.of("valid", ok);
    }
}
