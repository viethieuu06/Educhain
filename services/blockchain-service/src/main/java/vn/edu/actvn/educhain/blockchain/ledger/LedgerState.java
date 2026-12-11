package vn.edu.actvn.educhain.blockchain.ledger;

import jakarta.persistence.*;

/** World state mo phong cho che do local: khoa BATCH_<id> / CRED_<hash>, gia tri JSON. */
@Entity
@Table(name = "dev_ledger_state")
public class LedgerState {
    @Id
    @Column(name = "state_key", length = 100)
    private String key;
    @Column(name = "state_value", nullable = false, columnDefinition = "text")
    private String value;

    protected LedgerState() {}

    public LedgerState(String key, String value) {
        this.key = key;
        this.value = value;
    }

    public String getKey() { return key; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}
