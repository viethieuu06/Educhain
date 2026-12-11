package vn.edu.actvn.educhain.signing;

import java.security.PrivateKey;
import java.security.cert.X509Certificate;

/** Nguon khoa ky cua tung CSDT. keyId = ma CSDT. */
public interface KeyProvider {
    record KeyMaterial(PrivateKey privateKey, X509Certificate certificate) {}

    /** Tao khoa neu chua co, tra ve khoa hien tai. */
    KeyMaterial getOrCreate(String keyId);

    boolean exists(String keyId);
}
