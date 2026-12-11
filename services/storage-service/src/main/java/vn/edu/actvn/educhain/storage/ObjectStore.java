package vn.edu.actvn.educhain.storage;

import java.util.Optional;

/** Kho doi tuong luu tep PDF van bang (tep da ky la bat bien: chi ghi moi, khong ghi de). */
public interface ObjectStore {
    void put(String id, byte[] data) throws Exception;

    Optional<byte[]> get(String id) throws Exception;
}
