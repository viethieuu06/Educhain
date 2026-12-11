package vn.edu.actvn.educhain.identity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(nullable = false, unique = true, length = 50)
    private String username;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;
    @Column(length = 100)
    private String email;
    /** Ma CSDT; null voi quan tri he thong va nguoi hoc. */
    @Column(name = "institution_code", length = 20)
    private String institutionCode;
    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";
    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;
    @Column(name = "locked_until")
    private Instant lockedUntil;
    /** Khoa bi mat TOTP (Base32) - bat buoc voi vai tro SIGNER (NFR02). */
    @Column(name = "totp_secret", length = 64)
    private String totpSecret;
    @Column(name = "last_otp_step")
    private long lastOtpStep;
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role", length = 20)
    private Set<String> roles = new HashSet<>();

    protected User() {}

    public User(String username, String passwordHash, String fullName, String email, String institutionCode, Set<String> roles) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.email = email;
        this.institutionCode = institutionCode;
        this.roles = new HashSet<>(roles);
    }

    public boolean isLocked(Instant now) {
        return "LOCKED".equals(status) || (lockedUntil != null && lockedUntil.isAfter(now));
    }

    /** UC01 luong 3a: sai 5 lan lien tiep thi khoa 15 phut. */
    public void registerFailedLogin(Instant now) {
        failedAttempts++;
        if (failedAttempts >= 5) {
            lockedUntil = now.plusSeconds(15 * 60);
            failedAttempts = 0;
        }
    }

    public void registerSuccessfulLogin() {
        failedAttempts = 0;
        lockedUntil = null;
    }

    public UUID getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getInstitutionCode() { return institutionCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    /**
     * Xac thuc va "tieu thu" ma OTP: moi ma chi dung duoc mot lan (chong phat lai).
     * Sai ma duoc tinh vao so lan that bai de khoa tai khoan (BR - khoa sau 5 lan).
     */
    public boolean consumeOtp(String code, Instant now) {
        long step = Totp.matchedStep(totpSecret, code, now.getEpochSecond());
        if (step < 0 || step <= lastOtpStep) {
            registerFailedLogin(now);
            return false;
        }
        lastOtpStep = step;
        return true;
    }

    public String getTotpSecret() { return totpSecret; }
    public void setTotpSecret(String totpSecret) { this.totpSecret = totpSecret; }
    public Set<String> getRoles() { return roles; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean v) { this.mustChangePassword = v; }
    public int getFailedAttempts() { return failedAttempts; }
}
