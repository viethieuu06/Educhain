package vn.edu.actvn.educhain.verification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vn.edu.actvn.educhain.shared.security.InternalClients;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Truy van dong bo toi Credential, Blockchain, Institution, Wallet. */
@Component
class Peers {
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private final RestClient credential, blockchain, institution, wallet;

    Peers(InternalClients clients,
          @Value("${educhain.urls.credential}") String credentialUrl,
          @Value("${educhain.urls.blockchain}") String blockchainUrl,
          @Value("${educhain.urls.institution}") String institutionUrl,
          @Value("${educhain.urls.wallet}") String walletUrl) {
        this.credential = clients.forBaseUrl(credentialUrl);
        this.blockchain = clients.forBaseUrl(blockchainUrl);
        this.institution = clients.forBaseUrl(institutionUrl);
        this.wallet = clients.forBaseUrl(walletUrl);
    }

    Optional<Map<String, Object>> credentialByHash(String hash) {
        return get(credential, "/internal/credentials/by-hash/{x}", hash);
    }

    Optional<Map<String, Object>> credentialByCode(String code) {
        return get(credential, "/internal/credentials/by-code/{x}", code);
    }

    Optional<Map<String, Object>> credentialById(UUID id) {
        return get(credential, "/internal/credentials/{x}", id);
    }

    Optional<Map<String, Object>> ledgerRecord(String hash) {
        return get(blockchain, "/internal/ledger/records/{x}", hash);
    }

    Optional<Map<String, Object>> merkleProof(String hash) {
        return get(blockchain, "/internal/ledger/proofs/{x}", hash);
    }

    @SuppressWarnings("unchecked")
    List<String> institutionCertificates(String code) {
        return get(institution, "/internal/institutions/{x}", code)
                .map(m -> (List<String>) m.getOrDefault("certificates", List.of())).orElse(List.of());
    }

    /** Tra ve credentialId cua lien ket chia se; 404/410 khi khong ton tai, het han hoac bi thu hoi (BR09). */
    UUID resolveShare(String token) {
        try {
            Map<String, Object> m = wallet.get().uri("/internal/share-links/resolve/{t}", token).retrieve().body(MAP);
            return UUID.fromString((String) m.get("credentialId"));
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 410) throw new ApiException(HttpStatus.GONE, "SHARE_EXPIRED", "Liên kết chia sẻ đã hết hạn hoặc đã bị thu hồi");
            throw ApiException.notFound("Liên kết chia sẻ");
        } catch (ResourceAccessException e) {
            throw unavailable();
        }
    }

    private Optional<Map<String, Object>> get(RestClient client, String path, Object var) {
        try {
            return Optional.ofNullable(client.get().uri(path, var).retrieve().body(MAP));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (ResourceAccessException e) {
            throw unavailable();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is5xxServerError()) throw unavailable();
            throw e;
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                "Hệ thống xác minh tạm thời không truy vấn được sổ cái, vui lòng thử lại sau");
    }
}
