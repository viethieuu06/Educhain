package vn.edu.actvn.educhain.institution;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.security.CurrentUser;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.*;

/** UC03 Quan ly co so dao tao va QT01 Dang ky tham gia mang. */
@RestController
public class InstitutionController {
    private final InstitutionRepository institutions;
    private final InstitutionService service;

    public InstitutionController(InstitutionRepository institutions, InstitutionService service) {
        this.institutions = institutions;
        this.service = service;
    }

    public record RegisterRequest(@NotBlank @Pattern(regexp = "[A-Z0-9]{2,20}") String code, @NotBlank String name,
                                  @NotBlank String representative, @NotBlank @Email String contactEmail,
                                  @NotBlank String establishmentDecision) {}
    public record ReviewRequest(String note, String mspId) {}

    /** QT01 buoc 1: CSDT gui ho so (khong can dang nhap). */
    @PostMapping("/api/institutions/register")
    @Transactional
    public Map<String, Object> register(@Valid @RequestBody RegisterRequest r) {
        if (institutions.existsByCode(r.code())) throw ApiException.conflict("CODE_EXISTS", "Mã cơ sở đào tạo đã tồn tại");
        Institution i = institutions.save(new Institution(r.code(), r.name(), null, r.representative(), r.contactEmail(), r.establishmentDecision()));
        return InstitutionService.view(i);
    }

    @GetMapping("/api/institutions")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        CurrentUser.get().require(CurrentUser.ADMIN);
        return institutions.findAllByOrderByCreatedAtDesc().stream().map(InstitutionService::view).toList();
    }

    @GetMapping("/api/institutions/{code}")
    @Transactional(readOnly = true)
    public Map<String, Object> get(@PathVariable String code) {
        CurrentUser.get();
        return InstitutionService.view(institutions.findByCode(code).orElseThrow(() -> ApiException.notFound("Cơ sở đào tạo")));
    }

    /** UC03 buoc 3-5: phe duyet, gan MSP ID, tao khoa ky. */
    @PostMapping("/api/institutions/{id}/approve")
    @Transactional
    public Map<String, Object> approve(@PathVariable UUID id, @RequestBody(required = false) ReviewRequest r) {
        CurrentUser.get().require(CurrentUser.ADMIN);
        if (r != null && r.mspId() != null && !r.mspId().isBlank()) {
            institutions.findById(id).ifPresent(i -> i.setMspId(r.mspId()));
        }
        return InstitutionService.view(service.approve(id));
    }

    /** UC03 luong 3a: yeu cau bo sung ho so. */
    @PostMapping("/api/institutions/{id}/request-info")
    @Transactional
    public Map<String, Object> requestInfo(@PathVariable UUID id, @RequestBody ReviewRequest r) {
        CurrentUser.get().require(CurrentUser.ADMIN);
        Institution i = institutions.findById(id).orElseThrow(() -> ApiException.notFound("Cơ sở đào tạo"));
        i.setStatus(Institution.NEED_MORE_INFO);
        i.setReviewNote(r.note());
        return InstitutionService.view(i);
    }

    /** BR10: CSDT bi tam dung khong duoc phat hanh van bang moi. */
    @PostMapping("/api/institutions/{id}/suspend")
    @Transactional
    public Map<String, Object> suspend(@PathVariable UUID id) {
        CurrentUser.get().require(CurrentUser.ADMIN);
        Institution i = institutions.findById(id).orElseThrow(() -> ApiException.notFound("Cơ sở đào tạo"));
        i.setStatus(Institution.SUSPENDED);
        return InstitutionService.view(i);
    }

    // ------------------------------------------------------------- noi bo
    /** IInstitutionService.getPublicKey / getInstitution: dung boi Credential va Verification Service. */
    @GetMapping("/internal/institutions/{code}")
    @Transactional
    public Map<String, Object> internal(@PathVariable String code) {
        Institution i = institutions.findByCode(code).orElseThrow(() -> ApiException.notFound("Cơ sở đào tạo"));
        Map<String, Object> m = InstitutionService.view(i);
        m.put("certificates", Institution.ACTIVE.equals(i.getStatus()) || Institution.SUSPENDED.equals(i.getStatus())
                ? service.ensureKey(i) : List.of());
        return m;
    }
}
