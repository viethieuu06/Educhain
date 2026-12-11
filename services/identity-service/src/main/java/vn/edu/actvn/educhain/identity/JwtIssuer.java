package vn.edu.actvn.educhain.identity;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Component;
import vn.edu.actvn.educhain.shared.security.EduChainSecurityProperties;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** Cap JWT HS256: access token 15 phut, refresh token 8 gio (dac ta UC01). */
@Component
public class JwtIssuer {
    public static final long ACCESS_TTL = 15 * 60;
    public static final long REFRESH_TTL = 8 * 3600;
    private final MACSigner signer;

    public JwtIssuer(EduChainSecurityProperties props) throws JOSEException {
        this.signer = new MACSigner(props.getJwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String access(User u) {
        return sign(u, "access", ACCESS_TTL);
    }

    public String refresh(User u) {
        return sign(u, "refresh", REFRESH_TTL);
    }

    private String sign(User u, String typ, long ttl) {
        Instant now = Instant.now();
        JWTClaimsSet.Builder c = new JWTClaimsSet.Builder()
                .issuer("educhain-identity")
                .subject(u.getId().toString())
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(ttl)))
                .claim("typ", typ)
                .claim("preferred_username", u.getUsername())
                .claim("name", u.getFullName())
                .claim("roles", List.copyOf(u.getRoles()));
        if (u.getInstitutionCode() != null) c.claim("inst", u.getInstitutionCode());
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), c.build());
            jwt.sign(signer);
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }
}
