package vn.edu.actvn.educhain.wallet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.security.InternalClients;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Goi Credential Service: danh sach van bang cua nguoi hoc, tep PDF, yeu cau dinh chinh. */
@Component
class CredentialClient {
    private final RestClient client;

    CredentialClient(InternalClients clients, @Value("${educhain.urls.credential}") String url) {
        this.client = clients.forBaseUrl(url);
    }

    List<Map<String, Object>> mine(CurrentUser u) {
        if (u.institutionCode() == null) return List.of();
        return client.get().uri("/internal/holders/{i}/{s}/credentials", u.institutionCode(), u.username())
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }

    /** Van bang thuoc nguoi hoc hien tai; 404 neu khong phai cua ho (khong tiet lo su ton tai). */
    Map<String, Object> owned(CurrentUser u, UUID id) {
        return mine(u).stream().filter(c -> id.toString().equals(String.valueOf(c.get("id")))).findFirst()
                .orElseThrow(() -> ApiException.notFound("Văn bằng"));
    }

    byte[] file(UUID id) {
        return client.get().uri("/internal/credentials/{id}/file", id).retrieve().body(byte[].class);
    }

    Map<String, Object> createCorrection(Map<String, Object> body) {
        return client.post().uri("/internal/corrections").contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }

    List<Map<String, Object>> corrections(String username) {
        return client.get().uri(u -> u.path("/internal/corrections").queryParam("username", username).build())
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }
}
