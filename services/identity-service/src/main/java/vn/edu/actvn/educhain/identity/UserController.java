package vn.edu.actvn.educhain.identity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.util.Hashing;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.*;

/** UC02 Quan ly tai khoan va phan quyen (quan tri he thong). */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private static final Set<String> ROLES = Set.of(CurrentUser.ADMIN, CurrentUser.OFFICER, CurrentUser.SIGNER, CurrentUser.HOLDER);
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuditPublisher audit;

    public UserController(UserRepository users, PasswordEncoder encoder, AuditPublisher audit) {
        this.users = users;
        this.encoder = encoder;
        this.audit = audit;
    }

    public record CreateUserRequest(@NotBlank String username, @NotBlank String fullName, @Email String email,
                                    String institutionCode, @NotEmpty Set<String> roles, String password) {}
    public record StatusRequest(boolean locked) {}

    @GetMapping
    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        CurrentUser cu = CurrentUser.get().require(CurrentUser.ADMIN);
        return users.findAllByOrderByCreatedAtDesc().stream().map(UserController::view).toList();
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(@Valid @RequestBody CreateUserRequest req) {
        CurrentUser cu = CurrentUser.get().require(CurrentUser.ADMIN);
        if (!ROLES.containsAll(req.roles())) throw ApiException.badRequest("INVALID_ROLE", "Vai trò không hợp lệ");
        if (users.existsByUsername(req.username())) {
            throw ApiException.conflict("USERNAME_EXISTS", "Tên đăng nhập đã tồn tại");
        }
        boolean institutional = req.roles().contains(CurrentUser.OFFICER) || req.roles().contains(CurrentUser.SIGNER);
        if (institutional && (req.institutionCode() == null || req.institutionCode().isBlank())) {
            throw ApiException.badRequest("INSTITUTION_REQUIRED", "Cán bộ và lãnh đạo phải thuộc một cơ sở đào tạo");
        }
        String password = req.password() != null && !req.password().isBlank() ? req.password() : Hashing.randomToken(9);
        User u = new User(req.username(), encoder.encode(password), req.fullName(), req.email(),
                institutional ? req.institutionCode() : null, req.roles());
        u.setMustChangePassword(req.password() == null || req.password().isBlank());
        Map<String, Object> out = new LinkedHashMap<>();
        if (req.roles().contains(CurrentUser.SIGNER)) {
            String secret = Totp.newSecret();
            u.setTotpSecret(secret);
            out.put("totpSecret", secret);
            out.put("otpauthUri", Totp.otpauthUri("EduChain", u.getUsername(), secret));
        }
        users.save(u);
        audit.publish("USER_CREATED", cu.username(), "user", u.getId().toString());
        out.put("user", view(u));
        out.put("initialPassword", password);
        return out;
    }

    /** Khoa tai khoan (khong xoa tai khoan da tung ky - dac ta UC02). */
    @PatchMapping("/{id}/status")
    @Transactional
    public Map<String, Object> status(@PathVariable UUID id, @RequestBody StatusRequest req) {
        CurrentUser cu = CurrentUser.get().require(CurrentUser.ADMIN);
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("Tài khoản"));
        u.setStatus(req.locked() ? "LOCKED" : "ACTIVE");
        audit.publish(req.locked() ? "USER_LOCKED" : "USER_UNLOCKED", cu.username(), "user", id.toString());
        return view(u);
    }

    static Map<String, Object> view(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("institutionCode", u.getInstitutionCode());
        m.put("roles", new TreeSet<>(u.getRoles()));
        m.put("status", u.getStatus());
        m.put("otpEnabled", u.getTotpSecret() != null);
        m.put("mustChangePassword", u.isMustChangePassword());
        m.put("createdAt", u.getCreatedAt());
        return m;
    }
}
