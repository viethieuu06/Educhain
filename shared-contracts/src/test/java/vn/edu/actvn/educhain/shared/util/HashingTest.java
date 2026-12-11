package vn.edu.actvn.educhain.shared.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashingTest {
    @Test
    void sha256OfAbcMatchesFips180Vector() {
        // Vector chuan trong FIPS 180-4
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Hashing.sha256Hex("abc"));
    }

    @Test
    void verificationCodeHas12UnambiguousChars() {
        String c = Hashing.verificationCode();
        assertEquals(12, c.length());
        assertTrue(c.matches("[2-9A-HJ-KM-NP-Z]{12}"), c);
    }
}
