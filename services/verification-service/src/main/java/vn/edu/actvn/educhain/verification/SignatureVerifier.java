package vn.edu.actvn.educhain.verification;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.openssl.PEMParser;
import org.springframework.stereotype.Component;

import java.io.StringReader;
import java.util.Collection;
import java.util.List;

/**
 * Kiem tra chu ky PAdES trong tep PDF (UC14 buoc 4): chu ky toan ven, ByteRange phu het tep
 * (khong co noi dung chen them sau khi ky) va chung thu ky trung voi chung thu da dang ky cua CSDT.
 */
@Component
public class SignatureVerifier {

    public record Check(boolean present, boolean valid, boolean coversWholeFile, boolean trustedSigner,
                        String signerSubject, String signedAt, String verifyCode, String error) {
        public boolean ok() { return present && valid && coversWholeFile && trustedSigner; }
    }

    public Check check(byte[] pdf, List<String> trustedPems) {
        String verifyCode = null;
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            verifyCode = doc.getDocumentInformation().getCustomMetadataValue("EduChain-VerifyCode");
            List<PDSignature> sigs = doc.getSignatureDictionaries();
            if (sigs.isEmpty()) return new Check(false, false, false, false, null, null, verifyCode, "Tệp không có chữ ký số");
            PDSignature sig = sigs.get(sigs.size() - 1);
            int[] br = sig.getByteRange();
            boolean covers = br != null && br.length == 4 && br[0] == 0 && (long) br[2] + br[3] == pdf.length;

            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(sig.getSignedContent(pdf)), sig.getContents(pdf));
            SignerInformation si = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            Collection<X509CertificateHolder> certs = cms.getCertificates().getMatches(si.getSID());
            if (certs.isEmpty()) return new Check(true, false, covers, false, null, null, verifyCode, "Thiếu chứng thư ký");
            X509CertificateHolder cert = certs.iterator().next();
            boolean valid;
            try {
                valid = si.verify(new JcaSimpleSignerInfoVerifierBuilder().build(cert));
            } catch (org.bouncycastle.cms.CMSException e) {
                valid = false;   // digest khong khop: noi dung da bi sua
            }
            boolean trusted = false;
            for (String pem : trustedPems) {
                try (PEMParser p = new PEMParser(new StringReader(pem))) {
                    Object o = p.readObject();
                    if (o instanceof X509CertificateHolder h && java.util.Arrays.equals(h.getEncoded(), cert.getEncoded())) trusted = true;
                }
            }
            String at = sig.getSignDate() == null ? null : sig.getSignDate().toInstant().toString();
            return new Check(true, valid, covers, trusted, cert.getSubject().toString(), at, verifyCode, null);
        } catch (Exception e) {
            return new Check(false, false, false, false, null, null, verifyCode, "Không đọc được tệp PDF: " + e.getMessage());
        }
    }
}
