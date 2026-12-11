package vn.edu.actvn.educhain.shared.events;

/** Ten cac chu de Kafka (Bang 5.3 trong bao cao). */
public final class Topics {
    private Topics() {}

    public static final String BATCH_APPROVED = "batch.approved";
    public static final String CREDENTIAL_SIGNED = "credential.signed";
    public static final String CHAIN_ANCHORED = "chain.anchored";
    public static final String CHAIN_FAILED = "chain.failed";
    public static final String CREDENTIAL_REVOKED = "credential.revoked";
    /** Bo sung so voi bao cao: phat khi tung van bang da ISSUED de Identity tao tai khoan nguoi hoc. */
    public static final String CREDENTIAL_ISSUED = "credential.issued";
    public static final String NOTIFICATION_REQUESTED = "notification.requested";

    public static final String[] ALL = {BATCH_APPROVED, CREDENTIAL_SIGNED, CHAIN_ANCHORED, CHAIN_FAILED,
            CREDENTIAL_REVOKED, CREDENTIAL_ISSUED, NOTIFICATION_REQUESTED};
}
