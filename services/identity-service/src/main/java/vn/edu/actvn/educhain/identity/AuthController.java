package vn.edu.actvn.educhain.identity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.security.EduChainSecurityAutoConfiguration;
import vn.edu.actvn.educhain.shared.security.EduChainSecurityProperties;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** UC01 Dang nhap. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtIssuer issuer;
    private final JwtDecoder decoder;
    private final AuditPublisher audit;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtIssuer issuer, EduChainSecurityProperties props, AuditPublisher audit) {
        this.users = users;
        this.encoder = encoder;
        this.issuer = issuer;
        this.decoder = EduChainSecurityAutoConfiguration.rawDecoder(props.getJwtSecret());
        this.audit = audit;
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password, String otp) {}
    public record RefreshRequest(@NotBlank String refreshToken) {}
    public record ChangePasswordRequest(@NotBlank String oldPassword, @NotBlank String newPassword) {}

    @PostMapping("/login")
    @Transactional(noRollbackFor = ApiException.class)
    public Map<String, Object> login(@Valid @RequestBody LoginRequest req) {
        Instant now = Instant.now();
        User u = users.findByUsername(req.username())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Sai tên đăng nhập hoặc mật khẩu"));
        if (u.isLocked(now)) {
            throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Tài khoản đang bị khóa, thử lại sau 15 phút");
        }
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            u.registerFailedLogin(now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Sai tên đăng nhập hoặc mật khẩu");
        }
        // Buoc 4: tai khoan co vai tro ky phai nhap OTP (NFR02)
        if (u.getTotpSecret() != null) {
            if (req.otp() == null || req.otp().isBlank()) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_REQUIRED", "Nhập mã OTP 6 số");
            }
            if (!u.consumeOtp(req.otp(), now)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_INVALID", "Mã OTP sai hoặc đã hết hạn");
            }
        }
        u.registerSuccessfulLogin();
        audit.publish("LOGIN", u, "user", u.getId().toString());
        return tokens(u);
    }

    @PostMapping("/refresh")
    @Transactional(readOnly = true)
    public Map<String, Object> refresh(@Valid @RequestBody RefreshRequest req) {
        Jwt jwt;
        try {
            jwt = decoder.decode(req.refreshToken());
        } catch (JwtException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Refresh token không hợp lệ");
        }
        if (!"refresh".equals(jwt.getClaimAsString("typ"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Không phải refresh token");
        }
        User u = users.findById(UUID.fromString(jwt.getSubject())).orElseThrow(() -> ApiException.notFound("Tài khoản"));
        if (u.isLocked(Instant.now())) throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED", "Tài khoản đang bị khóa");
        return tokens(u);
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        CurrentUser cu = CurrentUser.get();
        User u = users.findById(cu.id()).orElseThrow(() -> ApiException.notFound("Tài khoản"));
        return UserController.view(u);
    }

    @PostMapping("/change-password")
    @Transactional
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        User u = users.findById(CurrentUser.get().id()).orElseThrow(() -> ApiException.notFound("Tài khoản"));
        if (!encoder.matches(req.oldPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("BAD_CREDENTIALS", "Mật khẩu cũ không đúng");
        }
        if (req.newPassword().length() < 8) throw ApiException.badRequest("WEAK_PASSWORD", "Mật khẩu tối thiểu 8 ký tự");
        u.setPasswordHash(encoder.encode(req.newPassword()));
        u.setMustChangePassword(false);
        return Map.of("status", "OK");
    }

    private Map<String, Object> tokens(User u) {
        return Map.of(
                "accessToken", issuer.access(u),
                "refreshToken", issuer.refresh(u),
                "expiresIn", JwtIssuer.ACCESS_TTL,
                "user", UserController.view(u));
    }
}
