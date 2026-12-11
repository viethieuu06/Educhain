package vn.edu.actvn.educhain.storage;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import vn.edu.actvn.educhain.shared.web.ApiException;

import java.util.Map;
import java.util.UUID;

/** put(file), get(id) - chi goi noi bo tu Credential Service. */
@RestController
@RequestMapping("/internal/files")
public class StorageController {
    private final ObjectStore store;

    public StorageController(ObjectStore store) {
        this.store = store;
    }

    @PutMapping(consumes = MediaType.APPLICATION_PDF_VALUE)
    public Map<String, Object> put(@RequestBody byte[] data) throws Exception {
        if (data.length == 0) throw ApiException.badRequest("EMPTY", "Tệp rỗng");
        String id = UUID.randomUUID() + ".pdf";
        store.put(id, data);
        return Map.of("fileId", id, "size", data.length);
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_PDF_VALUE)
    public byte[] get(@PathVariable String id) throws Exception {
        if (!id.matches("[0-9a-f-]{36}\\.pdf")) throw ApiException.badRequest("BAD_ID", "Mã tệp không hợp lệ");
        return store.get(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy tệp"));
    }
}
