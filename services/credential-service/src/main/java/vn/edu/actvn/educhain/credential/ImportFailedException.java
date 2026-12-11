package vn.edu.actvn.educhain.credential;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

/** Tep nhap co loi: tra ve danh sach loi theo dong, khong tao dot cap (UC05 luong 4a). */
class ImportFailedException extends RuntimeException {
    final List<ImportParser.RowError> errors;

    ImportFailedException(List<ImportParser.RowError> errors) {
        super("Tệp có " + errors.size() + " lỗi");
        this.errors = errors;
    }

    @RestControllerAdvice
    static class Handler {
        @ExceptionHandler(ImportFailedException.class)
        ResponseEntity<Map<String, Object>> handle(ImportFailedException e) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(Map.of("code", "IMPORT_INVALID", "message", e.getMessage(), "errors", e.errors));
        }
    }
}
