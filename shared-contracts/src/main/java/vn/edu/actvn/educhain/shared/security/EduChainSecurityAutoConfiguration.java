package vn.edu.actvn.educhain.shared.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.client.RestClient;
import vn.edu.actvn.educhain.shared.web.GlobalExceptionHandler;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;

/**
 * Cau hinh bao mat mac dinh cho moi service servlet:
 * - xac thuc JWT (HS256) do Identity Service cap, anh xa claim roles -> ROLE_*;
 * - /internal/** bao ve bang X-Internal-Token;
 * - cac duong dan public lay tu educhain.security.public-paths.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration",
        "org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(HttpSecurity.class)
@EnableConfigurationProperties(EduChainSecurityProperties.class)
public class EduChainSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtDecoder jwtDecoder(EduChainSecurityProperties props) {
        NimbusJwtDecoder decoder = rawDecoder(props.getJwtSecret());
        // Refresh token khong duoc dung de goi API
        OAuth2TokenValidator<Jwt> notRefresh = jwt -> "refresh".equals(jwt.getClaimAsString("typ"))
                ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "refresh token", null))
                : OAuth2TokenValidatorResult.success();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), notRefresh));
        return decoder;
    }

    /** Decoder chi kiem tra chu ky va han dung (Identity dung de doc refresh token). */
    public static NimbusJwtDecoder rawDecoder(String secret) {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityFilterChain eduChainFilterChain(HttpSecurity http, EduChainSecurityProperties props) throws Exception {
        String[] publicPaths = props.getPublicPaths().toArray(String[]::new);
        http.csrf(c -> c.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(new InternalTokenFilter(props.getInternalToken()), BasicAuthenticationFilter.class)
            .authorizeHttpRequests(a -> {
                a.requestMatchers("/internal/**", "/actuator/health/**", "/actuator/health", "/error").permitAll();
                if (publicPaths.length > 0) a.requestMatchers(publicPaths).permitAll();
                a.anyRequest().authenticated();
            })
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(rolesConverter())));
        return http.build();
    }

    static Converter<Jwt, AbstractAuthenticationToken> rolesConverter() {
        return jwt -> {
            List<String> roles = jwt.getClaimAsStringList("roles");
            Collection<GrantedAuthority> auth = roles == null ? List.of()
                    : roles.stream().map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r)).toList();
            return new JwtAuthenticationToken(jwt, auth, jwt.getSubject());
        };
    }

    @Bean
    @ConditionalOnMissingBean
    public InternalClients internalClients(RestClient.Builder builder, EduChainSecurityProperties props) {
        return new InternalClients(builder, props.getInternalToken());
    }

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }
}
