package vn.edu.actvn.educhain.identity;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TotpTest {
    /** Vector kiem thu cua RFC 6238 (SHA1, khoa "12345678901234567890"), lay 6 chu so cuoi. */
    @Test
    void matchesRfc6238Vectors() {
        String secret = Totp.base32Encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));
        assertEquals("287082", Totp.code(secret, 59L));
        assertEquals("081804", Totp.code(secret, 1111111109L));
        assertEquals("050471", Totp.code(secret, 1111111111L));
        assertEquals("005924", Totp.code(secret, 1234567890L));
        assertEquals("279037", Totp.code(secret, 2000000000L));
    }

    @Test
    void acceptsOneStepClockDriftOnly() {
        String s = Totp.newSecret();
        long now = 1_800_000_000L;
        assertTrue(Totp.verify(s, Totp.code(s, now - 30), now));
        assertTrue(Totp.verify(s, Totp.code(s, now + 30), now));
        assertFalse(Totp.verify(s, Totp.code(s, now - 90), now));
        assertFalse(Totp.verify(s, "12345", now));
    }

    @Test
    void base32RoundTrip() {
        byte[] data = {1, 2, 3, (byte) 250, 99};
        assertArrayEquals(data, Totp.base32Decode(Totp.base32Encode(data)));
    }

    @Test
    void lockoutAfterFiveFailures() {
        User u = new User("x", "h", "X", null, null, java.util.Set.of("OFFICER"));
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        for (int i = 0; i < 4; i++) u.registerFailedLogin(now);
        assertFalse(u.isLocked(now));
        u.registerFailedLogin(now);
        assertTrue(u.isLocked(now.plusSeconds(60)));
        assertFalse(u.isLocked(now.plusSeconds(16 * 60)));
    }

    @Test
    void otpCanBeUsedOnlyOnce() {
        User u = new User("ld", "h", "LD", null, "HVM", java.util.Set.of("SIGNER"));
        u.setTotpSecret("JBSWY3DPEHPK3PXP");
        java.time.Instant now = java.time.Instant.ofEpochSecond(1_700_000_000L);
        String code = Totp.code("JBSWY3DPEHPK3PXP", now.getEpochSecond());
        assertTrue(u.consumeOtp(code, now));
        assertFalse(u.consumeOtp(code, now.plusSeconds(5)), "phat lai cung ma phai bi tu choi");
        String next = Totp.code("JBSWY3DPEHPK3PXP", now.getEpochSecond() + 30);
        assertTrue(u.consumeOtp(next, now.plusSeconds(30)));
    }
}
