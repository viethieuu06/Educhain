package vn.edu.actvn.educhain.credential;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ImportParserTest {
    private static final String HEADER = "Mã SV,Họ tên,Ngày sinh,Email,Ngành,Xếp loại,Năm tốt nghiệp,Số hiệu,Số vào sổ\n";

    @Test
    void parsesValidCsvWithVietnameseHeaders() {
        String csv = "﻿" + HEADER
                + "AT170101,Nguyễn Văn An,15/03/2003,an@example.com,An toàn thông tin,Giỏi,2025,KS-2025-0001,001/KS\n"
                + "AT170102,\"Trần Thị Bình\",2003-07-01,,Công nghệ thông tin,trung binh kha,2025,KS-2025-0002,002/KS\n";
        ImportParser.Result r = ImportParser.parse("ds.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertTrue(r.ok(), r.errors().toString());
        assertEquals(2, r.rows().size());
        assertEquals(LocalDate.of(2003, 3, 15), r.rows().get(0).dateOfBirth());
        assertEquals("Trung bình khá", r.rows().get(1).classification());
        assertNull(r.rows().get(1).email());
    }

    @Test
    void reportsRowLevelErrors() {
        String csv = HEADER
                + "AT170101,Nguyễn Văn An,31/02/2003,sai-email,ATTT,Giỏi,2025,KS-1,001\n"
                + "AT170102,Lê Văn C,01/01/2003,c@x.vn,ATTT,Xuất sắc,1800,KS-1,002\n"
                + ",Phạm D,01/01/2003,d@x.vn,ATTT,Tốt,2025,KS-3,003\n";
        ImportParser.Result r = ImportParser.parse("ds.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertFalse(r.ok());
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 2 && e.column().equals("ngay_sinh")));
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 2 && e.column().equals("email")));
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 3 && e.column().equals("nam_tot_nghiep")));
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 3 && e.column().equals("so_hieu")), "trung so hieu trong tep");
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 4 && e.column().equals("ma_sv")));
        assertTrue(r.errors().stream().anyMatch(e -> e.line() == 4 && e.column().equals("xep_loai")));
    }

    @Test
    void reportsMissingColumns() {
        ImportParser.Result r = ImportParser.parse("ds.csv", "ma_sv,ho_ten\nA1234,X\n".getBytes(StandardCharsets.UTF_8));
        assertFalse(r.ok());
        assertTrue(r.errors().stream().anyMatch(e -> e.column().equals("so_hieu")));
    }

    @Test
    void rejectsUnsupportedFormat() {
        assertFalse(ImportParser.parse("ds.pdf", new byte[]{1}).ok());
    }

    @Test
    void parsesXlsx() throws Exception {
        byte[] bytes;
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = wb.createSheet();
            String[] h = HEADER.trim().split(",");
            var hr = sheet.createRow(0);
            for (int i = 0; i < h.length; i++) hr.createCell(i).setCellValue(h[i]);
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("AT170101");
            row.createCell(1).setCellValue("Nguyễn Văn An");
            row.createCell(2).setCellValue("15/03/2003");
            row.createCell(3).setCellValue("an@example.com");
            row.createCell(4).setCellValue("An toàn thông tin");
            row.createCell(5).setCellValue("Khá");
            row.createCell(6).setCellValue(2025);
            row.createCell(7).setCellValue("KS-2025-0001");
            row.createCell(8).setCellValue("001/KS");
            wb.write(out);
            bytes = out.toByteArray();
        }
        ImportParser.Result r = ImportParser.parse("ds.xlsx", bytes);
        assertTrue(r.ok(), r.errors().toString());
        assertEquals(2025, r.rows().get(0).graduationYear());
    }

    @Test
    void splitsQuotedCsv() {
        assertEquals(java.util.List.of("a", "b,c", "d\"e"), ImportParser.splitCsv("a,\"b,c\",\"d\"\"e\""));
    }
}
