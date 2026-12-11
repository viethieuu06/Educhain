package vn.edu.actvn.educhain.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.List;
import java.util.UUID;

/**
 * Thong tin nguoi dung lay tu JWT do Identity Service cap.
 * Claim: sub = userId, preferred_username, name, roles = [ADMIN|OFFICER|SIGNER|HOLDER], inst = ma CSDT.
 */
public record CurrentUser(UUID id, String username, String name, List<String> roles, String institutionCode) {

    public static final String ADMIN = "ADMIN";
    public static final String OFFICER = "OFFICER";
    public static final String SIGNER = "SIGNER";
    public static final String HOLDER = "HOLDER";

    public boolean has(String role) { return roles.contains(role); }

    public static CurrentUser get() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !(a.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Chưa đăng nhập");
        }
        List<String> roles = jwt.getClaimAsStringList("roles");
        return new CurrentUser(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString("preferred_username"),
                jwt.getClaimAsString("name"), roles == null ? List.of() : roles, jwt.getClaimAsString("inst"));
    }

    /** Kiem tra nguoi dung co it nhat mot vai tro trong danh sach (BR02). */
    public CurrentUser require(String... anyOf) {
        for (String r : anyOf) if (has(r)) return this;
        throw ApiException.forbidden("Bạn không có quyền thực hiện thao tác này");
    }

    /** Can bo/lanh dao chi thao tac tren du lieu cua CSDT minh. */
    public void requireInstitution(String code) {
        if (has(ADMIN)) return;
        if (institutionCode == null || !institutionCode.equals(code)) {
            throw ApiException.forbidden("Dữ liệu không thuộc cơ sở đào tạo của bạn");
        }
    }
}
