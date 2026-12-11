package vn.edu.actvn.educhain.signing;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PadesSignerTest {
    @TempDir
    Path keys;

    private static byte[] blankPdf() throws Exception {
        try (PDDocument d = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            d.addPage(new PDPage());
            d.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void signedPdfHasValidDetachedCmsCoveringWholeFile() throws Exception {
        LocalKeyStoreProvider provider = new LocalKeyStoreProvider(keys.toString(), "changeit");
        byte[] signed = new PadesSigner(provider).sign(blankPdf(), "HVM", "Lãnh đạo HVM", "Cấp văn bằng");

        try (PDDocument doc = Loader.loadPDF(signed)) {
            assertEquals(1, doc.getSignatureDictionaries().size());
            PDSignature sig = doc.getSignatureDictionaries().get(0);
            assertEquals("ETSI.CAdES.detached", sig.getSubFilter());
            int[] br = sig.getByteRange();
            assertEquals(0, br[0]);
            assertEquals(signed.length, br[2] + br[3], "ByteRange phai phu het tep");

            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(sig.getSignedContent(signed)),
                    sig.getContents(signed));
            SignerInformation si = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            X509CertificateHolder cert = (X509CertificateHolder) cms.getCertificates().getMatches(si.getSID()).iterator().next();
            assertTrue(si.verify(new JcaSimpleSignerInfoVerifierBuilder().build(cert)));
            assertNotNull(si.getSignedAttributes().get(org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signingCertificateV2));
            assertTrue(cert.getSubject().toString().contains("HVM"));
        }
    }

    @Test
    void tamperingBreaksSignature() throws Exception {
        LocalKeyStoreProvider provider = new LocalKeyStoreProvider(keys.toString(), "changeit");
        byte[] signed = new PadesSigner(provider).sign(blankPdf(), "HVM", "Lãnh đạo HVM", "Cấp văn bằng");
        signed[20] ^= 0x01;   // sua 1 bit trong vung duoc ky
        try (PDDocument doc = Loader.loadPDF(signed)) {
            PDSignature sig = doc.getSignatureDictionaries().get(0);
            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(sig.getSignedContent(signed)),
                    sig.getContents(signed));
            SignerInformation si = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            X509CertificateHolder cert = (X509CertificateHolder) cms.getCertificates().getMatches(si.getSID()).iterator().next();
            var verifier = new JcaSimpleSignerInfoVerifierBuilder().build(cert);
            assertThrows(org.bouncycastle.cms.CMSSignerDigestMismatchException.class, () -> si.verify(verifier));
        } catch (java.io.IOException parseError) {
            // tep hong den muc khong doc duoc cung la ket qua hop le cho kiem thu nay
        }
    }

    @Test
    void rejectsInvalidKeyId() throws Exception {
        LocalKeyStoreProvider provider = new LocalKeyStoreProvider(keys.toString(), "changeit");
        assertThrows(IllegalArgumentException.class, () -> provider.getOrCreate("../etc"));
    }
}
