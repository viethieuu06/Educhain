package vn.edu.actvn.educhain.institution;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import vn.edu.actvn.educhain.shared.security.InternalClients;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.time.LocalDate;
import java.util.*;

@Service
public class InstitutionService {
    private final InstitutionRepository institutions;
    private final InstitutionKeyRepository keys;
    private final RestClient signing;

    public InstitutionService(InstitutionRepository institutions, InstitutionKeyRepository keys, InternalClients clients,
                              @Value("${educhain.urls.signing:http://localhost:8084}") String signingUrl) {
        this.institutions = institutions;
        this.keys = keys;
        this.signing = clients.forBaseUrl(signingUrl);
    }

    public record KeyResponse(String keyId, String certificatePem) {}

    /** QT01: phe duyet to chuc - tao khoa ky trong Signing Service va luu chung thu. */
    @Transactional
    public Institution approve(UUID id) {
        Institution inst = institutions.findById(id).orElseThrow(() -> ApiException.notFound("Cơ sở đào tạo"));
        if (Institution.ACTIVE.equals(inst.getStatus())) return inst;
        if (inst.getMspId() == null || inst.getMspId().isBlank()) {
            throw ApiException.badRequest("MSP_REQUIRED", "Chưa gán MSP ID của tổ chức trên mạng Fabric");
        }
        ensureKey(inst);
        inst.setStatus(Institution.ACTIVE);
        inst.setReviewNote(null);
        return inst;
    }

    /** Dam bao CSDT da co chung thu ky; tao moi neu chua co (dung cho CSDT mau). */
    @Transactional
    public List<String> ensureKey(Institution inst) {
        List<InstitutionKey> existing = keys.findByInstitutionIdOrderByValidFromDesc(inst.getId());
        if (!existing.isEmpty()) return existing.stream().map(InstitutionKey::getCertificatePem).toList();
        KeyResponse k = signing.post().uri("/internal/keys/{keyId}", inst.getCode()).retrieve().body(KeyResponse.class);
        if (k == null) throw new IllegalStateException("Signing Service khong tra ve chung thu");
        keys.save(new InstitutionKey(inst.getId(), k.certificatePem(), LocalDate.now()));
        return List.of(k.certificatePem());
    }

    public static Map<String, Object> view(Institution i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("code", i.getCode());
        m.put("name", i.getName());
        m.put("mspId", i.getMspId());
        m.put("representative", i.getRepresentative());
        m.put("contactEmail", i.getContactEmail());
        m.put("establishmentDecision", i.getEstablishmentDecision());
        m.put("status", i.getStatus());
        m.put("reviewNote", i.getReviewNote());
        m.put("createdAt", i.getCreatedAt());
        return m;
    }
}
