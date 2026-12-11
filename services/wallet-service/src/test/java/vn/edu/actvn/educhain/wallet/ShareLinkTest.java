package vn.edu.actvn.educhain.wallet;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

class ShareLinkTest {
    @Test
    void usableOnlyBeforeExpiryAndWhenNotRevoked() {
        ShareLink l = new ShareLink();
        Instant now = Instant.now();
        l.expiresAt = now.plus(1, ChronoUnit.DAYS);
        assertTrue(l.usable(now));
        assertFalse(l.usable(now.plus(2, ChronoUnit.DAYS)));
        l.revoked = true;
        assertFalse(l.usable(now));
    }
}
