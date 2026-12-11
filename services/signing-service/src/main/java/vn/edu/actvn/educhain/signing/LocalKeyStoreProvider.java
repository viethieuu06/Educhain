package vn.edu.actvn.educhain.signing;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.KeyUsage;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kho khoa PKCS#12 cuc bo: moi CSDT mot tep <keyId>.p12 chua khoa EC P-256 va chung thu tu ky.
 * Trong trien khai that, chung thu do to chuc cung cap chung thu so (CA) cap.
 */
@Component
public class LocalKeyStoreProvider implements KeyProvider {
    private final Path dir;
    private final char[] password;
    private final ConcurrentHashMap<String, KeyMaterial> cache = new ConcurrentHashMap<>();

    public LocalKeyStoreProvider(@Value("${educhain.signing.keystore-dir:./keys}") String dir,
                                 @Value("${educhain.signing.keystore-password:changeit}") String password) throws Exception {
        this.dir = Path.of(dir);
        this.password = password.toCharArray();
        Files.createDirectories(this.dir);
    }

    @Override
    public boolean exists(String keyId) {
        return cache.containsKey(keyId) || Files.exists(file(keyId));
    }

    @Override
    public synchronized KeyMaterial getOrCreate(String keyId) {
        if (!keyId.matches("[A-Z0-9]{2,20}")) throw new IllegalArgumentException("keyId khong hop le");
        return cache.computeIfAbsent(keyId, k -> {
            try {
                return Files.exists(file(k)) ? load(k) : create(k);
            } catch (Exception e) {
                throw new IllegalStateException("Khong tao/doc duoc khoa " + k, e);
            }
        });
    }

    private Path file(String keyId) {
        return dir.resolve(keyId + ".p12");
    }

    private KeyMaterial load(String keyId) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(file(keyId))) {
            ks.load(in, password);
        }
        return new KeyMaterial((PrivateKey) ks.getKey("sign", password), (X509Certificate) ks.getCertificate("sign"));
    }

    private KeyMaterial create(String keyId) throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair kp = g.generateKeyPair();
        X500Name subject = new X500Name("CN=" + keyId + " - EduChain Signing, O=" + keyId + ", C=VN");
        Instant now = Instant.now();
        JcaX509v3CertificateBuilder b = new JcaX509v3CertificateBuilder(subject, new BigInteger(64, new SecureRandom()),
                Date.from(now.minus(1, ChronoUnit.DAYS)), Date.from(now.plus(5 * 365, ChronoUnit.DAYS)), subject, kp.getPublic());
        b.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));
        b.addExtension(Extension.keyUsage, true, new KeyUsage(KeyUsage.digitalSignature | KeyUsage.nonRepudiation));
        X509Certificate cert = new JcaX509CertificateConverter()
                .getCertificate(b.build(new JcaContentSignerBuilder("SHA256withECDSA").build(kp.getPrivate())));
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(null, null);
        ks.setKeyEntry("sign", kp.getPrivate(), password, new Certificate[]{cert});
        try (OutputStream out = Files.newOutputStream(file(keyId))) {
            ks.store(out, password);
        }
        return new KeyMaterial(kp.getPrivate(), cert);
    }
}
