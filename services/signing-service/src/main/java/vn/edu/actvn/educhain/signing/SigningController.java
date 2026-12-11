package vn.edu.actvn.educhain.signing;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.StringWriter;
import java.security.cert.CertificateEncodingException;
import java.util.Base64;
import java.util.Map;

/** ISigningService: sign(document, keyId), getCertificate(keyId) - chi goi noi bo. */
@RestController
@RequestMapping("/internal")
public class SigningController {
    private final KeyProvider keys;
    private final PadesSigner signer;

    public SigningController(KeyProvider keys, PadesSigner signer) {
        this.keys = keys;
        this.signer = signer;
    }

    @PostMapping("/keys/{keyId}")
    public Map<String, String> create(@PathVariable String keyId) throws CertificateEncodingException {
        return Map.of("keyId", keyId, "certificatePem", pem(keys.getOrCreate(keyId)));
    }

    @GetMapping("/keys/{keyId}/certificate")
    public Map<String, String> certificate(@PathVariable String keyId) throws CertificateEncodingException {
        return Map.of("keyId", keyId, "certificatePem", pem(keys.getOrCreate(keyId)));
    }

    @PostMapping(value = "/sign", consumes = MediaType.APPLICATION_PDF_VALUE, produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] sign(@RequestParam String keyId, @RequestParam(defaultValue = "Lãnh đạo cơ sở đào tạo") String signer,
                       @RequestBody byte[] pdf) throws IOException {
        return this.signer.sign(pdf, keyId, signer, "Phát hành văn bằng điện tử EduChain");
    }

    static String pem(KeyProvider.KeyMaterial km) throws CertificateEncodingException {
        StringWriter w = new StringWriter();
        w.write("-----BEGIN CERTIFICATE-----\n");
        w.write(Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(km.certificate().getEncoded()));
        w.write("\n-----END CERTIFICATE-----\n");
        return w.toString();
    }
}
