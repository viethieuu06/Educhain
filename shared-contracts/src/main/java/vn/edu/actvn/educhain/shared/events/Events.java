package vn.edu.actvn.educhain.shared.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Cac su kien trao doi qua Kafka giua cac microservice.
 * Moi su kien deu mang eventId de consumer xu ly luy dang (idempotent).
 */
public final class Events {
    private Events() {}

    public record BatchApproved(UUID eventId, UUID batchId, String institutionCode, String approvedBy, Instant at) {}

    /** Credential Service -> Blockchain Service: cac van ban cua dot da duoc ky, cho ghi so cai. */
    public record CredentialSigned(UUID eventId, UUID batchId, String institutionCode, String issuerMsp,
                                   List<String> hashes, Instant at) {}

    /** Blockchain Service -> Credential Service: giao dich ghi dot da duoc xac nhan. */
    public record ChainAnchored(UUID eventId, UUID batchId, String merkleRoot, List<String> txIds,
                                long blockNumber, Instant at) {}

    public record ChainFailed(UUID eventId, UUID batchId, String reason, int attempts, Instant at) {}

    public record CredentialRevoked(UUID eventId, UUID credentialId, String sha256Hash, String institutionCode,
                                    String reasonCode, String holderEmail, Instant at) {}

    public record CredentialIssued(UUID eventId, UUID credentialId, String institutionCode, String studentCode,
                                   String holderName, String holderEmail, Instant at) {}

    public record NotificationRequested(UUID eventId, String to, String subject, String body, Instant at) {}
}
