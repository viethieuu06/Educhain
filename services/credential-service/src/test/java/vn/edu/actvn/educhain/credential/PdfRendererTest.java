package vn.edu.actvn.educhain.credential;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PdfRendererTest {
    @Test
    void rendersVietnameseTextMetadataAndEmbeddedJson() throws Exception {
        DegreeTemplate t = new DegreeTemplate();
        t.degreeTitle = "BẰNG KỸ SƯ";
        IssuanceBatch b = new IssuanceBatch();
        b.template = t;
        Holder h = new Holder();
        h.studentCode = "AT170101";
        Credential c = new Credential();
        c.batch = b;
        c.holder = h;
        c.institutionCode = "HVM";
        c.fullName = "Nguyễn Văn An";
        c.dateOfBirth = LocalDate.of(2003, 3, 15);
        c.major = "An toàn thông tin";
        c.classification = "Giỏi";
        c.graduationYear = 2025;
        c.serialNo = "KS-2025-0001";
        c.registryNo = "001/KS";
        c.verifyCode = "ABCD2345EFGH";

        PdfRenderer renderer = new PdfRenderer(new ObjectMapper());
        // UC07: ban nhap co chu BAN NHAP va khong co ma xac minh
        byte[] draft = renderer.render(new PdfRenderer.Input(c, "Học viện Kỹ thuật mật mã",
                "BẰNG KỸ SƯ", "123/QĐ-HVM", "http://localhost:3000/verify?code=ABCD2345EFGH"), true);
        try (PDDocument doc = Loader.loadPDF(draft)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("BẢN NHÁP"));
            assertFalse(text.contains("ABCD2345EFGH"), "ban nhap khong duoc co ma xac minh");
            assertNull(doc.getDocumentInformation().getCustomMetadataValue(PdfRenderer.META_VERIFY_CODE));
        }

        // Ban phat hanh thay the (UC12): co ma xac minh va ghi chu so hieu van bang cu
        byte[] pdf = renderer.render(new PdfRenderer.Input(c, "Học viện Kỹ thuật mật mã",
                "BẰNG KỸ SƯ", "123/QĐ-HVM", "http://localhost:3000/verify?code=ABCD2345EFGH", "KS-2025-0000"), false);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("Nguyễn Văn An"), text);
            assertTrue(text.contains("BẰNG KỸ SƯ"));
            assertTrue(text.contains("ABCD2345EFGH"));
            assertFalse(text.contains("BẢN NHÁP"));
            assertTrue(text.contains("thay thế văn bằng số hiệu KS-2025-0000"), text);
            assertEquals("ABCD2345EFGH", doc.getDocumentInformation().getCustomMetadataValue(PdfRenderer.META_VERIFY_CODE));
            PDDocumentNameDictionary names = doc.getDocumentCatalog().getNames();
            var spec = names.getEmbeddedFiles().getNames().get("credential.json");
            String json = new String(spec.getEmbeddedFile().toByteArray());
            assertTrue(json.contains("\"serialNo\" : \"KS-2025-0001\""), json);
        }
    }
}
