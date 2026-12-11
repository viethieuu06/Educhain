package vn.edu.actvn.educhain.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Cau hinh bao mat dung chung.
 * educhain.security.jwt-secret   : khoa HMAC (>= 32 byte) do Identity Service dung de ky JWT.
 * educhain.security.internal-token: token bi mat giua cac service cho cac endpoint /internal/**.
 * educhain.security.public-paths : cac duong dan khong can dang nhap cua tung service.
 */
@ConfigurationProperties(prefix = "educhain.security")
public class EduChainSecurityProperties {
    private String jwtSecret = "change-me-change-me-change-me-change-me-32b";
    private String internalToken = "dev-internal-token";
    private List<String> publicPaths = new ArrayList<>();

    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    public String getInternalToken() { return internalToken; }
    public void setInternalToken(String internalToken) { this.internalToken = internalToken; }
    public List<String> getPublicPaths() { return publicPaths; }
    public void setPublicPaths(List<String> publicPaths) { this.publicPaths = publicPaths; }
}
