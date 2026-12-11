package vn.edu.actvn.educhain.verification;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.io.ByteArrayOutputStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VerificationServiceTest {
    private static final String HASH = "a".repeat(64);
    private static final String CODE = "ABCD2345EFGH";
    private final Peers peers = mock(Peers.class);
    private final ResultCache cache = mock(ResultCache.class);
    private final VerificationLogRepository logs = mock(VerificationLogRepository.class);
    private final VerificationService service = new VerificationService(peers, cache, new SignatureVerifier(), logs);
    private final VerificationService.Caller caller = new VerificationService.Caller("CODE", "1.2.3.4", null);

    private static Map<String, Object> credential() {
        Map<String, Object> m = new HashMap<>();
        m.put("id", UUID.randomUUID().toString());
        m.put("sha256Hash", HASH);
        m.put("verifyCode", CODE);
        m.put("fullName", "Nguyễn Văn An");
        m.put("email", "an@example.com");
        m.put("institutionCode", "HVM");
        return m;
    }

    @BeforeEach
    void setUp() {
        when(cache.get(any())).thenReturn(Optional.empty());
        when(cache.hashForCode(any())).thenReturn(Optional.empty());
        when(peers.merkleProof(any())).thenReturn(Optional.empty());
    }

    private void ledger(String status) {
        when(peers.ledgerRecord(HASH)).thenReturn(Optional.of(Map.of("status", status, "issuerMsp", "Org1MSP", "batchId", "b1")));
    }

    @Test
    void validWhenLedgerSaysIssuedAndHidesPrivateFields() {
        when(peers.credentialByCode(CODE)).thenReturn(Optional.of(credential()));
        ledger("ISSUED");
        Map<String, Object> r = service.byCode("abcd2345efgh", caller);
        assertEquals("VALID", r.get("result"));
        @SuppressWarnings("unchecked") Map<String, Object> c = (Map<String, Object>) r.get("credential");
        assertEquals("Nguyễn Văn An", c.get("fullName"));
        assertFalse(c.containsKey("email"), "khong lo email nguoi hoc");
        assertFalse(r.containsKey("credentialId"));
        verify(logs).save(argThat(l -> "VALID".equals(l.result) && "HVM".equals(l.institutionCode)));
        verify(cache).put(eq(HASH), any());
    }

    @Test
    void ledgerIsSourceOfTruthForRevocation() {
        Map<String, Object> cred = credential();
        cred.put("status", "ISSUED");   // CSDL chua cap nhat nhung so cai da thu hoi
        when(peers.credentialByCode(CODE)).thenReturn(Optional.of(cred));
        ledger("REVOKED");
        assertEquals("REVOKED", service.byCode(CODE, caller).get("result"));
    }

    @Test
    void notAnchoredMeansNotFound() {
        when(peers.credentialByCode(CODE)).thenReturn(Optional.of(credential()));
        when(peers.ledgerRecord(HASH)).thenReturn(Optional.empty());
        assertEquals("NOT_FOUND", service.byCode(CODE, caller).get("result"));
    }

    @Test
    void unknownCode() {
        when(peers.credentialByCode(CODE)).thenReturn(Optional.empty());
        assertEquals("NOT_FOUND", service.byCode(CODE, caller).get("result"));
    }

    @Test
    void rejectsMalformedCode() {
        assertThrows(ApiException.class, () -> service.byCode("12'; drop", caller));
    }

    @Test
    void modifiedFileCarryingRealVerifyCodeIsTampered() throws Exception {
        byte[] pdf;
        try (PDDocument d = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            d.addPage(new PDPage());
            d.getDocumentInformation().setCustomMetadataValue("EduChain-VerifyCode", CODE);
            d.save(out);
            pdf = out.toByteArray();
        }
        when(peers.credentialByHash(any())).thenReturn(Optional.empty());
        when(peers.credentialByCode(CODE)).thenReturn(Optional.of(credential()));
        Map<String, Object> r = service.byFile(pdf, caller);
        assertEquals("TAMPERED", r.get("result"));
        SignatureVerifier.Check sig = (SignatureVerifier.Check) r.get("signature");
        assertFalse(sig.present());
    }

    @Test
    void rejectsNonPdf() {
        assertThrows(ApiException.class, () -> service.byFile("hello world".getBytes(), caller));
    }
}
