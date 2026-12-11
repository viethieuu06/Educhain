package vn.edu.actvn.educhain.blockchain;

import org.junit.jupiter.api.Test;
import vn.edu.actvn.educhain.blockchain.ledger.LedgerException;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RetryTest {
    private final AnchorService svc = new AnchorService(null, null, null, null, null, null, 200, 5, 1);

    @Test
    void retriesTransientErrorsUntilSuccess() {
        AtomicInteger calls = new AtomicInteger();
        String r = svc.withRetry(() -> {
            if (calls.incrementAndGet() < 3) throw new LedgerException(LedgerException.Kind.UNAVAILABLE, "peer down");
            return "ok";
        }, "b1");
        assertEquals("ok", r);
        assertEquals(3, calls.get());
    }

    @Test
    void givesUpAfterFiveAttempts() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(LedgerException.class, () -> svc.withRetry(() -> {
            calls.incrementAndGet();
            throw new LedgerException(LedgerException.Kind.UNAVAILABLE, "peer down");
        }, "b1"));
        assertEquals(5, calls.get());
    }

    @Test
    void doesNotRetryRuleViolations() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(LedgerException.class, () -> svc.withRetry(() -> {
            calls.incrementAndGet();
            throw new LedgerException(LedgerException.Kind.ALREADY_EXISTS, "hash already anchored");
        }, "b1"));
        assertEquals(1, calls.get());
    }
}
