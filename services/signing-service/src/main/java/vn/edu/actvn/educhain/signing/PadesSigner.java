package vn.edu.actvn.educhain.signing;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.bouncycastle.asn1.ASN1EncodableVector;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.ess.ESSCertIDv2;
import org.bouncycastle.asn1.ess.SigningCertificateV2;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Calendar;
import java.util.List;

/**
 * Ky PDF theo PAdES baseline-B: chu ky CMS tach roi (ETSI.CAdES.detached),
 * co thuoc tinh ky ESS signing-certificate-v2 gan chung thu vao chu ky (ETSI EN 319 142-1).
 */
@Component
public class PadesSigner {
    private final KeyProvider keys;

    public PadesSigner(KeyProvider keys) {
        this.keys = keys;
    }

    public byte[] sign(byte[] pdf, String keyId, String signerName, String reason) throws IOException {
        KeyProvider.KeyMaterial km = keys.getOrCreate(keyId);
        try (PDDocument doc = Loader.loadPDF(pdf); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDSignature sig = new PDSignature();
            sig.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            sig.setSubFilter(PDSignature.SUBFILTER_ETSI_CADES_DETACHED);
            sig.setName(signerName);
            sig.setReason(reason);
            sig.setLocation("Việt Nam");
            sig.setSignDate(Calendar.getInstance());
            SignatureOptions opts = new SignatureOptions();
            opts.setPreferredSignatureSize(SignatureOptions.DEFAULT_SIGNATURE_SIZE * 2);
            doc.addSignature(sig, cms(km), opts);
            doc.saveIncremental(out);
            opts.close();
            return out.toByteArray();
        }
    }

    private SignatureInterface cms(KeyProvider.KeyMaterial km) {
        return (InputStream content) -> {
            try {
                ESSCertIDv2 certId = new ESSCertIDv2(new AlgorithmIdentifier(NISTObjectIdentifiers.id_sha256),
                        MessageDigest.getInstance("SHA-256").digest(km.certificate().getEncoded()));
                ASN1EncodableVector attrs = new ASN1EncodableVector();
                attrs.add(new Attribute(PKCSObjectIdentifiers.id_aa_signingCertificateV2,
                        new DERSet(new SigningCertificateV2(new ESSCertIDv2[]{certId}))));

                ContentSigner signer = new JcaContentSignerBuilder("SHA256withECDSA").build(km.privateKey());
                CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
                gen.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                        .setSignedAttributeGenerator(new DefaultSignedAttributeTableGenerator(new AttributeTable(attrs)))
                        .build(signer, km.certificate()));
                gen.addCertificates(new JcaCertStore(List.of(km.certificate())));
                CMSSignedData data = gen.generate(new CMSProcessableByteArray(content.readAllBytes()), false);
                return data.getEncoded();
            } catch (Exception e) {
                throw new IOException("Ky CMS that bai", e);
            }
        };
    }
}
