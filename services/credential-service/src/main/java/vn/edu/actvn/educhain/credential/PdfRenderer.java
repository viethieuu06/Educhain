package vn.edu.actvn.educhain.credential;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sinh tep PDF van bang tu mau (UC07 xem truoc, UC10 phat hanh).
 * Tep nhung credential.json (du lieu may doc duoc) va metadata EduChain-VerifyCode de Verification Service
 * phat hien tep bi sua (TAMPERED) khi gia tri bam khong khop.
 */
@Component
class PdfRenderer {
    static final String META_VERIFY_CODE = "EduChain-VerifyCode";
    static final String META_CREDENTIAL_ID = "EduChain-CredentialId";
    private static final DateTimeFormatter VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final ObjectMapper json;

    PdfRenderer(ObjectMapper json) {
        this.json = json;
    }

    /** replacesSerial: so hieu van bang cu khi day la van bang thay the (UC12), nguoc lai null. */
    record Input(Credential c, String institutionName, String degreeTitle, String decisionNo, String verifyUrl, String replacesSerial) {
        Input(Credential c, String institutionName, String degreeTitle, String decisionNo, String verifyUrl) {
            this(c, institutionName, degreeTitle, decisionNo, verifyUrl, null);
        }
    }

    byte[] render(Input in, boolean draft) throws IOException {
        Credential c = in.c();
        try (PDDocument doc = new PDDocument()) {
            PDRectangle size = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()); // A4 ngang
            PDPage page = new PDPage(size);
            doc.addPage(page);
            PDFont regular = font(doc, "DejaVuSerif.ttf");
            PDFont bold = font(doc, "DejaVuSerif-Bold.ttf");
            PDFont italic = font(doc, "DejaVuSerif-Italic.ttf");
            float w = size.getWidth(), h = size.getHeight();
            Color red = new Color(0x9B, 0x1C, 0x1C), dark = new Color(0x1F, 0x29, 0x37);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.setStrokingColor(red);
                cs.setLineWidth(3);
                cs.addRect(24, 24, w - 48, h - 48);
                cs.stroke();
                cs.setLineWidth(0.8f);
                cs.addRect(32, 32, w - 64, h - 64);
                cs.stroke();

                float y = h - 80;
                center(cs, bold, 13, "CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM", w, y, dark);
                center(cs, bold, 12, "Độc lập - Tự do - Hạnh phúc", w, y -= 18, dark);
                center(cs, italic, 11, "HIỆU TRƯỞNG/GIÁM ĐỐC " + in.institutionName().toUpperCase(), w, y -= 34, dark);
                center(cs, regular, 11, "cấp", w, y -= 18, dark);
                center(cs, bold, 30, in.degreeTitle(), w, y -= 46, red);

                y -= 40;
                float lx = 150, vx = 330;
                y = line(cs, regular, bold, "Cho:", c.fullName, lx, vx, y);
                y = line(cs, regular, bold, "Ngày sinh:", c.dateOfBirth.format(VN), lx, vx, y);
                y = line(cs, regular, bold, "Ngành đào tạo:", c.major, lx, vx, y);
                y = line(cs, regular, bold, "Xếp loại tốt nghiệp:", c.classification, lx, vx, y);
                y = line(cs, regular, bold, "Năm tốt nghiệp:", String.valueOf(c.graduationYear), lx, vx, y);
                y = line(cs, regular, bold, "Quyết định công nhận:", in.decisionNo(), lx, vx, y);

                text(cs, regular, 10, "Số hiệu: " + c.serialNo, 60, 70, dark);
                text(cs, regular, 10, "Số vào sổ cấp văn bằng: " + c.registryNo, 60, 56, dark);
                // UC07: ban nhap khong mang ma xac minh, ma chi xuat hien tren ban phat hanh
                String code = draft ? "Mã xác minh: cấp khi phát hành" : "Mã xác minh: " + c.verifyCode;
                text(cs, bold, 11, code, w - 60 - bold.getStringWidth(code) / 1000 * 11, 70, red);
                if (!draft) {
                    String url = in.verifyUrl();
                    text(cs, regular, 8, url, w - 60 - regular.getStringWidth(url) / 1000 * 8, 56, dark);
                }
                if (in.replacesSerial() != null) {
                    center(cs, italic, 10, "Văn bằng này thay thế văn bằng số hiệu " + in.replacesSerial(), w, 108, red);
                }
                center(cs, italic, 10, "Văn bằng điện tử có chữ ký số của cơ sở đào tạo và được neo trên sổ cái blockchain EduChain",
                        w, 92, dark);

                if (draft) watermark(cs, bold, w, h);
            }

            embedJson(doc, c, in, draft);
            PDDocumentInformation info = doc.getDocumentInformation();
            info.setTitle(in.degreeTitle() + " - " + c.fullName);
            info.setAuthor(in.institutionName());
            info.setCreator("EduChain");
            info.setCreationDate(Calendar.getInstance());
            if (!draft) {
                info.setCustomMetadataValue(META_VERIFY_CODE, c.verifyCode);
                info.setCustomMetadataValue(META_CREDENTIAL_ID, c.id.toString());
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private void embedJson(PDDocument doc, Credential c, Input in, boolean draft) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("credentialId", c.id);
        if (!draft) data.put("verifyCode", c.verifyCode);
        if (in.replacesSerial() != null) data.put("replacesSerialNo", in.replacesSerial());
        data.put("institution", in.institutionName());
        data.put("institutionCode", c.institutionCode);
        data.put("degree", in.degreeTitle());
        data.put("fullName", c.fullName);
        data.put("dateOfBirth", c.dateOfBirth.toString());
        data.put("major", c.major);
        data.put("classification", c.classification);
        data.put("graduationYear", c.graduationYear);
        data.put("serialNo", c.serialNo);
        data.put("registryNo", c.registryNo);
        data.put("decisionNo", in.decisionNo());
        byte[] bytes = json.writerWithDefaultPrettyPrinter().writeValueAsBytes(data);

        PDEmbeddedFile ef = new PDEmbeddedFile(doc, new ByteArrayInputStream(bytes));
        ef.setSubtype("application/json");
        ef.setSize(bytes.length);
        PDComplexFileSpecification fs = new PDComplexFileSpecification();
        fs.setFile("credential.json");
        fs.setFileUnicode("credential.json");
        fs.setEmbeddedFile(ef);
        fs.setFileDescription("Dữ liệu văn bằng dạng máy đọc được");
        PDEmbeddedFilesNameTreeNode files = new PDEmbeddedFilesNameTreeNode();
        files.setNames(Map.of("credential.json", fs));
        PDDocumentNameDictionary names = new PDDocumentNameDictionary(doc.getDocumentCatalog());
        names.setEmbeddedFiles(files);
        doc.getDocumentCatalog().setNames(names);
    }

    private static PDFont font(PDDocument doc, String name) throws IOException {
        try (InputStream in = PdfRenderer.class.getResourceAsStream("/fonts/" + name)) {
            if (in == null) throw new IOException("Thiếu phông " + name);
            return PDType0Font.load(doc, in);
        }
    }

    private static void center(PDPageContentStream cs, PDFont f, float size, String s, float w, float y, Color color) throws IOException {
        text(cs, f, size, s, (w - f.getStringWidth(s) / 1000 * size) / 2, y, color);
    }

    private static void text(PDPageContentStream cs, PDFont f, float size, String s, float x, float y, Color color) throws IOException {
        cs.beginText();
        cs.setNonStrokingColor(color);
        cs.setFont(f, size);
        cs.newLineAtOffset(x, y);
        cs.showText(s);
        cs.endText();
    }

    private static float line(PDPageContentStream cs, PDFont label, PDFont value, String l, String v, float lx, float vx, float y) throws IOException {
        Color dark = new Color(0x1F, 0x29, 0x37);
        text(cs, label, 13, l, lx, y, dark);
        text(cs, value, 14, v, vx, y, dark);
        return y - 26;
    }

    private static void watermark(PDPageContentStream cs, PDFont f, float w, float h) throws IOException {
        PDExtendedGraphicsState gs = new PDExtendedGraphicsState();
        gs.setNonStrokingAlphaConstant(0.18f);
        cs.setGraphicsStateParameters(gs);
        cs.beginText();
        cs.setNonStrokingColor(Color.RED);
        cs.setFont(f, 60);
        cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(25), w * 0.18f, h * 0.22f));
        cs.showText("BẢN NHÁP - CHƯA CÓ GIÁ TRỊ");
        cs.endText();
    }
}
