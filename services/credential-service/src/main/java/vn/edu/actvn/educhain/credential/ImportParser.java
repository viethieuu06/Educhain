package vn.edu.actvn.educhain.credential;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Doc va kiem tra danh sach tot nghiep tu tep .xlsx/.csv (UC05, BR01).
 * Dong tieu de bat buoc; ten cot khong phan biet hoa thuong va dau tieng Viet.
 */
final class ImportParser {
    static final int MAX_ROWS = 5000;
    static final List<String> CLASSIFICATIONS = List.of("Xuất sắc", "Giỏi", "Khá", "Trung bình khá", "Trung bình");

    record Row(int line, String studentCode, String fullName, LocalDate dateOfBirth, String email, String major,
               String classification, int graduationYear, String serialNo, String registryNo) {}

    record RowError(int line, String column, String message) {}

    record Result(List<Row> rows, List<RowError> errors) {
        boolean ok() { return errors.isEmpty() && !rows.isEmpty(); }
    }

    /** Cot chuan -> cac ten duoc chap nhan (da bo dau, viet thuong). */
    private static final Map<String, List<String>> COLUMNS = new LinkedHashMap<>();

    static {
        COLUMNS.put("ma_sv", List.of("ma_sv", "ma sv", "ma sinh vien", "ma nguoi hoc", "student_code", "mssv"));
        COLUMNS.put("ho_ten", List.of("ho_ten", "ho ten", "ho va ten", "full_name"));
        COLUMNS.put("ngay_sinh", List.of("ngay_sinh", "ngay sinh", "date_of_birth", "dob"));
        COLUMNS.put("email", List.of("email"));
        COLUMNS.put("nganh", List.of("nganh", "nganh dao tao", "major"));
        COLUMNS.put("xep_loai", List.of("xep_loai", "xep loai", "classification"));
        COLUMNS.put("nam_tot_nghiep", List.of("nam_tot_nghiep", "nam tot nghiep", "graduation_year"));
        COLUMNS.put("so_hieu", List.of("so_hieu", "so hieu", "so hieu van bang", "serial_no"));
        COLUMNS.put("so_vao_so", List.of("so_vao_so", "so vao so", "so vao so cap bang", "registry_no"));
    }

    private ImportParser() {}

    static Result parse(String filename, byte[] content) {
        List<List<String>> table;
        try {
            String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".xlsx")) table = readXlsx(content);
            else if (lower.endsWith(".csv")) table = readCsv(content);
            else return new Result(List.of(), List.of(new RowError(0, "file", "Chỉ hỗ trợ tệp .xlsx hoặc .csv")));
        } catch (Exception e) {
            return new Result(List.of(), List.of(new RowError(0, "file", "Không đọc được tệp: " + e.getMessage())));
        }
        if (table.isEmpty()) return new Result(List.of(), List.of(new RowError(0, "file", "Tệp rỗng")));

        Map<String, Integer> idx = new HashMap<>();
        List<String> header = table.get(0);
        for (int i = 0; i < header.size(); i++) {
            String h = normalize(header.get(i));
            for (var en : COLUMNS.entrySet()) if (en.getValue().contains(h)) idx.put(en.getKey(), i);
        }
        List<RowError> errors = new ArrayList<>();
        for (String key : COLUMNS.keySet()) {
            if (!idx.containsKey(key)) errors.add(new RowError(1, key, "Thiếu cột bắt buộc"));
        }
        if (!errors.isEmpty()) return new Result(List.of(), errors);
        if (table.size() - 1 > MAX_ROWS) {
            return new Result(List.of(), List.of(new RowError(0, "file", "Tối đa " + MAX_ROWS + " dòng mỗi đợt")));
        }

        List<Row> rows = new ArrayList<>();
        Map<String, Integer> serialSeen = new HashMap<>();
        Map<String, Integer> studentSeen = new HashMap<>();
        int thisYear = Year.now().getValue();
        for (int r = 1; r < table.size(); r++) {
            List<String> cells = table.get(r);
            int line = r + 1;
            if (cells.stream().allMatch(String::isBlank)) continue;
            java.util.function.Function<String, String> get = k -> {
                int i = idx.get(k);
                return i < cells.size() ? cells.get(i).trim() : "";
            };
            int before = errors.size();
            String code = get.apply("ma_sv"), name = get.apply("ho_ten"), email = get.apply("email"),
                    major = get.apply("nganh"), cls = get.apply("xep_loai"), serial = get.apply("so_hieu"),
                    registry = get.apply("so_vao_so");
            for (String k : COLUMNS.keySet()) {
                if (!k.equals("email") && get.apply(k).isEmpty()) errors.add(new RowError(line, k, "Không được để trống"));
            }
            if (!code.isEmpty() && !code.matches("[A-Za-z0-9]{4,20}")) errors.add(new RowError(line, "ma_sv", "Chỉ gồm chữ và số, 4-20 ký tự"));
            if (!name.isEmpty() && (name.length() > 150 || !name.matches("[\\p{L} .'-]+"))) errors.add(new RowError(line, "ho_ten", "Họ tên không hợp lệ"));
            if (!email.isEmpty() && !email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")) errors.add(new RowError(line, "email", "Email không hợp lệ"));
            LocalDate dob = null;
            if (!get.apply("ngay_sinh").isEmpty()) {
                dob = parseDate(get.apply("ngay_sinh"));
                if (dob == null) errors.add(new RowError(line, "ngay_sinh", "Ngày sinh phải có dạng dd/MM/yyyy"));
                else if (dob.isBefore(LocalDate.of(1940, 1, 1)) || dob.isAfter(LocalDate.now().minusYears(15))) {
                    errors.add(new RowError(line, "ngay_sinh", "Ngày sinh không hợp lý"));
                }
            }
            String clsNorm = CLASSIFICATIONS.stream().filter(c -> normalize(c).equals(normalize(cls))).findFirst().orElse(null);
            if (!cls.isEmpty() && clsNorm == null) errors.add(new RowError(line, "xep_loai", "Phải là một trong: " + String.join(", ", CLASSIFICATIONS)));
            int year = 0;
            if (!get.apply("nam_tot_nghiep").isEmpty()) {
                try {
                    year = (int) Double.parseDouble(get.apply("nam_tot_nghiep"));
                    if (year < 1990 || year > thisYear + 1) errors.add(new RowError(line, "nam_tot_nghiep", "Năm tốt nghiệp không hợp lý"));
                } catch (NumberFormatException e) {
                    errors.add(new RowError(line, "nam_tot_nghiep", "Phải là số"));
                }
            }
            if (!serial.isEmpty()) {
                Integer dup = serialSeen.putIfAbsent(serial.toUpperCase(Locale.ROOT), line);
                if (dup != null) errors.add(new RowError(line, "so_hieu", "Trùng số hiệu với dòng " + dup));
            }
            if (!code.isEmpty()) {
                Integer dup = studentSeen.putIfAbsent(code.toUpperCase(Locale.ROOT), line);
                if (dup != null) errors.add(new RowError(line, "ma_sv", "Trùng mã người học với dòng " + dup));
            }
            if (errors.size() == before) {
                rows.add(new Row(line, code.toUpperCase(Locale.ROOT), name, dob, email.isEmpty() ? null : email, major, clsNorm,
                        year, serial.toUpperCase(Locale.ROOT), registry));
            }
        }
        if (rows.isEmpty() && errors.isEmpty()) errors.add(new RowError(0, "file", "Tệp không có dòng dữ liệu"));
        return new Result(rows, errors);
    }

    static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd');
        return n.replaceAll("\\s+", " ");
    }

    static LocalDate parseDate(String s) {
        for (String p : List.of("dd/MM/uuuu", "d/M/uuuu", "uuuu-MM-dd")) {
            try {
                return LocalDate.parse(s, DateTimeFormatter.ofPattern(p).withResolverStyle(java.time.format.ResolverStyle.STRICT));
            } catch (DateTimeParseException ignored) {
                // thu mau tiep theo
            }
        }
        return null;
    }

    private static List<List<String>> readXlsx(byte[] content) throws Exception {
        List<List<String>> out = new ArrayList<>();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            for (org.apache.poi.ss.usermodel.Row row : sheet) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < Math.max(row.getLastCellNum(), 0); c++) {
                    Cell cell = row.getCell(c, org.apache.poi.ss.usermodel.Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    if (cell == null) cells.add("");
                    else if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                        LocalDate d = cell.getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                        cells.add(d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                    } else cells.add(fmt.formatCellValue(cell));
                }
                out.add(cells);
            }
        }
        return out;
    }

    private static List<List<String>> readCsv(byte[] content) throws Exception {
        List<List<String>> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = r.readLine()) != null) {
                if (first && line.startsWith("﻿")) line = line.substring(1);
                first = false;
                out.add(splitCsv(line));
            }
        }
        return out;
    }

    /** Tach dong CSV co ho tro dau ngoac kep. */
    static List<String> splitCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        char sep = line.contains(";") && !line.contains(",") ? ';' : ',';
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else if (ch == '"') quoted = false;
                else cur.append(ch);
            } else if (ch == '"') quoted = true;
            else if (ch == sep) {
                cells.add(cur.toString());
                cur.setLength(0);
            } else cur.append(ch);
        }
        cells.add(cur.toString());
        return cells;
    }
}
