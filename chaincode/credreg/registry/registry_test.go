package registry

import (
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"strings"
	"testing"
)

type memStore map[string][]byte

func (m memStore) Get(k string) ([]byte, error) { return m[k], nil }
func (m memStore) Put(k string, v []byte) error { m[k] = v; return nil }

func h(s string) string { x := sha256.Sum256([]byte(s)); return hex.EncodeToString(x[:]) }

func reg(s memStore, msp string) *Registry {
	return &Registry{S: s, Caller: msp, Now: "2026-01-01T00:00:00Z"}
}

const batch = "11111111-2222-3333-4444-555555555555"

func mustErr(t *testing.T, err error, contains string) {
	t.Helper()
	if err == nil || !strings.Contains(err.Error(), contains) {
		t.Fatalf("want error containing %q, got %v", contains, err)
	}
}

func TestAnchorAndQuery(t *testing.T) {
	s := memStore{}
	r := reg(s, "Org1MSP")
	if err := r.AnchorBatch(batch, h("root"), 2, []string{h("a"), h("b")}); err != nil {
		t.Fatal(err)
	}
	rec, err := r.QueryRecord(h("a"))
	if err != nil || rec.Status != StatusIssued || rec.IssuerMsp != "Org1MSP" || rec.BatchID != batch {
		t.Fatalf("unexpected record %+v %v", rec, err)
	}
	b, _ := r.QueryBatch(batch)
	if b.MerkleRoot != h("root") || b.Count != 2 {
		t.Fatalf("unexpected batch %+v", b)
	}
	_, err = r.QueryRecord(h("zzz"))
	mustErr(t, err, "does not exist")
}

func TestDuplicateHashRejected_BR05(t *testing.T) {
	s := memStore{}
	r := reg(s, "Org1MSP")
	_ = r.AnchorBatch(batch, h("root"), 1, []string{h("a")})
	mustErr(t, r.AnchorBatch(batch, h("root"), 1, []string{h("c")}), "already anchored")
	mustErr(t, r.AnchorBatch("99999999-2222-3333-4444-555555555555", h("r2"), 1, []string{h("a")}), "already anchored")
	mustErr(t, r.AnchorBatch("88888888-2222-3333-4444-555555555555", h("r3"), 2, []string{h("d"), h("d")}), "already anchored")
	if _, err := r.QueryBatch("99999999-2222-3333-4444-555555555555"); err == nil {
		t.Fatal("failed anchor must not leave a batch record")
	}
}

func TestAppendOnlyByIssuer(t *testing.T) {
	s := memStore{}
	_ = reg(s, "Org1MSP").AnchorBatch(batch, h("root"), 3, []string{h("a")})
	mustErr(t, reg(s, "Org2MSP").AppendHashes(batch, []string{h("b")}), "only issuer")
	if err := reg(s, "Org1MSP").AppendHashes(batch, []string{h("b"), h("c")}); err != nil {
		t.Fatal(err)
	}
}

func TestChunkLimit(t *testing.T) {
	var hs []string
	for i := 0; i <= MaxHashesPerTx; i++ {
		hs = append(hs, h(fmt.Sprint(i)))
	}
	mustErr(t, reg(memStore{}, "Org1MSP").AnchorBatch(batch, h("root"), len(hs), hs), "1-200")
}

func TestRevokeRules_BR06_BR08(t *testing.T) {
	s := memStore{}
	_ = reg(s, "Org1MSP").AnchorBatch(batch, h("root"), 1, []string{h("a")})
	mustErr(t, reg(s, "Org2MSP").Revoke(h("a"), "FRAUD"), "only issuer")
	mustErr(t, reg(s, "Org1MSP").Revoke(h("a"), "BAD"), "invalid reason")
	if err := reg(s, "Org1MSP").Revoke(h("a"), "FRAUD"); err != nil {
		t.Fatal(err)
	}
	rec, _ := reg(s, "Org1MSP").QueryRecord(h("a"))
	if rec.Status != StatusRevoked || rec.ReasonCode != "FRAUD" || rec.RevokedAt == "" {
		t.Fatalf("unexpected %+v", rec)
	}
	mustErr(t, reg(s, "Org1MSP").Revoke(h("a"), "ERROR"), "credential is REVOKED")
}

func TestReplace(t *testing.T) {
	s := memStore{}
	r := reg(s, "Org1MSP")
	_ = r.AnchorBatch(batch, h("root"), 1, []string{h("old")})
	_ = r.AnchorBatch("22222222-2222-3333-4444-555555555555", h("root2"), 1, []string{h("new")})
	mustErr(t, reg(s, "Org2MSP").Replace(h("old"), h("new")), "not allowed")
	mustErr(t, r.Replace(h("old"), h("old")), "not allowed")
	if err := r.Replace(h("old"), h("new")); err != nil {
		t.Fatal(err)
	}
	rec, _ := r.QueryRecord(h("old"))
	if rec.Status != StatusReplaced || rec.ReplacedBy != h("new") {
		t.Fatalf("unexpected %+v", rec)
	}
	mustErr(t, r.Revoke(h("old"), "ERROR"), "credential is REPLACED")
}

func TestInputValidation(t *testing.T) {
	r := reg(memStore{}, "Org1MSP")
	mustErr(t, r.AnchorBatch("x", h("root"), 1, []string{h("a")}), "invalid batch id")
	mustErr(t, r.AnchorBatch(batch, "nothex", 1, []string{h("a")}), "invalid merkle root")
	mustErr(t, r.AnchorBatch(batch, h("root"), 1, []string{"ABC"}), "invalid hash")
}
