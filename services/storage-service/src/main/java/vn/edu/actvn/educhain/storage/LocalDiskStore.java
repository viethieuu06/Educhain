package vn.edu.actvn.educhain.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.*;
import java.util.Optional;

/** Luu tep ra thu muc cuc bo - chi de chay thu khong can MinIO (EDUCHAIN_STORAGE_MODE=local). */
@Component
@ConditionalOnProperty(name = "educhain.storage.mode", havingValue = "local")
public class LocalDiskStore implements ObjectStore {
    private final Path dir;

    public LocalDiskStore(@Value("${educhain.storage.local-dir:./data/files}") String dir) throws Exception {
        this.dir = Files.createDirectories(Path.of(dir));
    }

    @Override
    public void put(String id, byte[] data) throws Exception {
        Files.write(dir.resolve(id), data, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    @Override
    public Optional<byte[]> get(String id) throws Exception {
        Path p = dir.resolve(id);
        return Files.exists(p) ? Optional.of(Files.readAllBytes(p)) : Optional.empty();
    }
}
