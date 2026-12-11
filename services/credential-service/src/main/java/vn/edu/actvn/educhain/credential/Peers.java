package vn.edu.actvn.educhain.credential;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vn.edu.actvn.educhain.shared.security.InternalClients;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.Map;

/** Loi goi dong bo toi cac service khac qua endpoint /internal (Hinh 4.x - giao tiep dong bo). */
@Component
class Peers {
    private final RestClient identity, institution, signing, storage, blockchain;

    Peers(InternalClients clients,
          @Value("${educhain.urls.identity}") String identityUrl,
          @Value("${educhain.urls.institution}") String institutionUrl,
          @Value("${educhain.urls.signing}") String signingUrl,
          @Value("${educhain.urls.storage}") String storageUrl,
          @Value("${educhain.urls.blockchain}") String blockchainUrl) {
        this.identity = clients.forBaseUrl(identityUrl);
        this.institution = clients.forBaseUrl(institutionUrl);
        this.signing = clients.forBaseUrl(signingUrl);
        this.storage = clients.forBaseUrl(storageUrl);
        this.blockchain = clients.forBaseUrl(blockchainUrl);
    }

    record InstitutionInfo(String code, String name, String mspId, String status) {}

    InstitutionInfo institution(String code) {
        Map<String, Object> m = institution.get().uri("/internal/institutions/{c}", code).retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return new InstitutionInfo(code, (String) m.get("name"), (String) m.get("mspId"), (String) m.get("status"));
    }

    /** Xac thuc OTP cua lanh dao truoc khi ky (BR04). */
    void requireOtp(java.util.UUID userId, String otp) {
        if (otp == null || !otp.matches("\\d{6}")) throw ApiException.badRequest("OTP_INVALID", "Mã OTP phải gồm 6 chữ số");
        Map<String, Object> r = identity.post().uri("/internal/otp/verify").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("userId", userId, "code", otp)).retrieve().body(new ParameterizedTypeReference<>() {});
        if (r == null || !Boolean.TRUE.equals(r.get("valid"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_INVALID", "Mã OTP không đúng hoặc đã hết hạn");
        }
    }

    byte[] sign(byte[] pdf, String keyId, String signer) {
        return signing.post().uri(u -> u.path("/internal/sign").queryParam("keyId", keyId).queryParam("signer", signer).build())
                .contentType(MediaType.APPLICATION_PDF).body(pdf).retrieve().body(byte[].class);
    }

    String store(byte[] pdf) {
        Map<String, Object> r = storage.put().uri("/internal/files").contentType(MediaType.APPLICATION_PDF).body(pdf)
                .retrieve().body(new ParameterizedTypeReference<>() {});
        return (String) r.get("fileId");
    }

    byte[] load(String fileId) {
        return storage.get().uri("/internal/files/{id}", fileId).retrieve().body(byte[].class);
    }

    record TxResult(String txId, long blockNumber) {}

    /** Thu hoi tren so cai - dong bo, that bai thi khong doi trang thai (UC12 luong 6a). */
    TxResult ledgerRevoke(String hash, String reasonCode, String msp) {
        return ledger("/internal/ledger/revoke", Map.of("hash", hash, "reasonCode", reasonCode, "issuerMsp", msp));
    }

    TxResult ledgerReplace(String oldHash, String newHash, String msp) {
        return ledger("/internal/ledger/replace", Map.of("oldHash", oldHash, "newHash", newHash, "issuerMsp", msp));
    }

    private TxResult ledger(String path, Map<String, Object> body) {
        try {
            return blockchain.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(TxResult.class);
        } catch (ResourceAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "LEDGER_UNAVAILABLE", "Không kết nối được mạng blockchain, vui lòng thử lại sau");
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 503) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "LEDGER_UNAVAILABLE", "Mạng blockchain đang bận, vui lòng thử lại sau");
            }
            throw new ApiException(HttpStatus.CONFLICT, "LEDGER_REJECTED", "Sổ cái từ chối giao dịch: " + e.getResponseBodyAsString());
        }
    }
}
