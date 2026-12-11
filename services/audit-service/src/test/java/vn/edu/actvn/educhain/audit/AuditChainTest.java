package vn.edu.actvn.educhain.audit;

import org.junit.jupiter.api.Test;
import vn.edu.actvn.educhain.shared.util.Hashing;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AuditChainTest {
    private static AuditLog entry(String prev, String detail) {
        AuditLog a = new AuditLog();
        a.prevHash = prev;
        a.topic = "audit.events";
        a.action = "REVOKE_CREDENTIAL";
        a.actor = "lanhdao.hvm";
        a.detail = detail;
        a.payload = "{}";
        a.createdAt = Instant.parse("2026-01-01T00:00:00Z");
        a.entryHash = Hashing.sha256Hex(a.canonical());
        return a;
    }

    @Test
    void editingAnEntryChangesItsHash() {
        AuditLog a = entry(AuditRecorder.GENESIS, "ly do A");
        String original = a.entryHash;
        a.detail = "ly do B";
        assertNotEquals(original, Hashing.sha256Hex(a.canonical()));
    }

    @Test
    void entriesAreChained() {
        AuditLog a = entry(AuditRecorder.GENESIS, "1");
        AuditLog b = entry(a.entryHash, "2");
        assertEquals(a.entryHash, b.prevHash);
        assertNotEquals(a.entryHash, b.entryHash);
    }
}
