package vn.edu.actvn.educhain.blockchain.ledger;

/** Loi tu so cai. retryable = true voi loi mang/endorsement tam thoi. */
public class LedgerException extends RuntimeException {
    public enum Kind { ALREADY_EXISTS, NOT_FOUND, FORBIDDEN, INVALID_STATE, UNAVAILABLE }

    private final Kind kind;

    public LedgerException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public LedgerException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() { return kind; }

    public boolean retryable() { return kind == Kind.UNAVAILABLE; }
}
