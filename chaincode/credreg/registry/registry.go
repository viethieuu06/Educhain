// Package registry chua toan bo quy tac nghiep vu cua chaincode CredentialRegistry (muc 5.3.2).
// Goi nay chi dung thu vien chuan de kiem thu doc lap voi Fabric; contract.go noi no voi ChaincodeStub.
package registry

import (
	"encoding/json"
	"errors"
	"fmt"
	"regexp"
)

// Trang thai van bang tren so cai.
const (
	StatusIssued   = "ISSUED"
	StatusRevoked  = "REVOKED"
	StatusReplaced = "REPLACED"
)

// Store la world state toi gian (GetState/PutState cua Fabric).
type Store interface {
	Get(key string) ([]byte, error)
	Put(key string, value []byte) error
}

// Batch la ban ghi BATCH_<batchId>.
type Batch struct {
	MerkleRoot string `json:"merkleRoot"`
	IssuerMsp  string `json:"issuerMsp"`
	Count      int    `json:"count"`
	AnchoredAt string `json:"anchoredAt"`
}

// Record la ban ghi CRED_<sha256> (Bang 5.5).
type Record struct {
	BatchID    string `json:"batchId"`
	IssuerMsp  string `json:"issuerMsp"`
	Status     string `json:"status"`
	IssuedAt   string `json:"issuedAt"`
	RevokedAt  string `json:"revokedAt,omitempty"`
	ReasonCode string `json:"reasonCode,omitempty"`
	ReplacedBy string `json:"replacedBy,omitempty"`
}

// Registry thuc thi cac giao dich; Caller la MSP ID cua ben goi lay tu chung thu giao dich,
// Now la thoi diem giao dich (tx timestamp) de ket qua giong nhau tren moi peer chung thuc.
type Registry struct {
	S      Store
	Caller string
	Now    string
}

// ErrNotFound duoc tra ve khi khoa khong ton tai.
var ErrNotFound = errors.New("does not exist")

var (
	hashRe  = regexp.MustCompile(`^[0-9a-f]{64}$`)
	batchRe = regexp.MustCompile(`^[0-9a-fA-F-]{8,64}$`)
	reasons = map[string]bool{"FRAUD": true, "ERROR": true, "DISCIPLINE": true, "OTHER": true}
)

// MaxHashesPerTx gioi han so hash moi giao dich (tach lo 200 - muc 5.3.3).
const MaxHashesPerTx = 200

// AnchorBatch ghi dot cap moi cung lo hash dau tien.
func (r *Registry) AnchorBatch(batchID, merkleRoot string, total int, hashes []string) error {
	if !batchRe.MatchString(batchID) {
		return fmt.Errorf("invalid batch id")
	}
	if !hashRe.MatchString(merkleRoot) {
		return fmt.Errorf("invalid merkle root")
	}
	if total < len(hashes) || total <= 0 {
		return fmt.Errorf("invalid total count")
	}
	if b, err := r.S.Get("BATCH_" + batchID); err != nil {
		return err
	} else if b != nil {
		return fmt.Errorf("batch %s already anchored", batchID)
	}
	if err := r.writeHashes(batchID, hashes); err != nil {
		return err
	}
	return r.put("BATCH_"+batchID, Batch{MerkleRoot: merkleRoot, IssuerMsp: r.Caller, Count: total, AnchoredAt: r.Now})
}

// AppendHashes ghi them lo hash cho dot da neo (chi to chuc da neo dot).
func (r *Registry) AppendHashes(batchID string, hashes []string) error {
	b, err := r.QueryBatch(batchID)
	if err != nil {
		return err
	}
	if b.IssuerMsp != r.Caller {
		return fmt.Errorf("only issuer %s can append to batch", b.IssuerMsp)
	}
	return r.writeHashes(batchID, hashes)
}

func (r *Registry) writeHashes(batchID string, hashes []string) error {
	if len(hashes) == 0 || len(hashes) > MaxHashesPerTx {
		return fmt.Errorf("a transaction carries 1-%d hashes", MaxHashesPerTx)
	}
	seen := map[string]bool{}
	for _, h := range hashes {
		if !hashRe.MatchString(h) {
			return fmt.Errorf("invalid hash %q", h)
		}
		if seen[h] {
			return fmt.Errorf("hash %s already anchored", h)
		}
		seen[h] = true
		if v, err := r.S.Get("CRED_" + h); err != nil {
			return err
		} else if v != nil { // BR05: khong ghi trung gia tri bam
			return fmt.Errorf("hash %s already anchored", h)
		}
	}
	for _, h := range hashes {
		if err := r.put("CRED_"+h, Record{BatchID: batchID, IssuerMsp: r.Caller, Status: StatusIssued, IssuedAt: r.Now}); err != nil {
			return err
		}
	}
	return nil
}

// Revoke thu hoi van bang: chi to chuc phat hanh (BR06), khong hoan tac (BR08).
func (r *Registry) Revoke(hash, reasonCode string) error {
	if !reasons[reasonCode] {
		return fmt.Errorf("invalid reason code %q", reasonCode)
	}
	rec, err := r.QueryRecord(hash)
	if err != nil {
		return err
	}
	if rec.IssuerMsp != r.Caller {
		return fmt.Errorf("only issuer %s can revoke", rec.IssuerMsp)
	}
	if rec.Status != StatusIssued {
		return fmt.Errorf("credential is %s", rec.Status)
	}
	rec.Status = StatusRevoked
	rec.RevokedAt = r.Now
	rec.ReasonCode = reasonCode
	return r.put("CRED_"+hash, rec)
}

// Replace danh dau van bang cu da duoc thay bang van bang dinh chinh (UC12).
func (r *Registry) Replace(oldHash, newHash string) error {
	old, err := r.QueryRecord(oldHash)
	if err != nil {
		return err
	}
	fresh, err := r.QueryRecord(newHash)
	if err != nil {
		return err
	}
	if old.IssuerMsp != r.Caller || fresh.IssuerMsp != r.Caller {
		return fmt.Errorf("replace not allowed for caller %s", r.Caller)
	}
	if oldHash == newHash || fresh.Status != StatusIssued {
		return fmt.Errorf("replace not allowed: new credential must be a different, issued credential")
	}
	if old.Status != StatusIssued {
		return fmt.Errorf("credential is %s", old.Status)
	}
	old.Status = StatusReplaced
	old.ReplacedBy = newHash
	return r.put("CRED_"+oldHash, old)
}

// QueryRecord doc ban ghi van bang.
func (r *Registry) QueryRecord(hash string) (*Record, error) {
	if !hashRe.MatchString(hash) {
		return nil, fmt.Errorf("invalid hash %q", hash)
	}
	var rec Record
	if err := r.get("CRED_"+hash, &rec); err != nil {
		return nil, err
	}
	return &rec, nil
}

// QueryBatch doc ban ghi dot cap.
func (r *Registry) QueryBatch(batchID string) (*Batch, error) {
	var b Batch
	if err := r.get("BATCH_"+batchID, &b); err != nil {
		return nil, err
	}
	return &b, nil
}

func (r *Registry) get(key string, out interface{}) error {
	v, err := r.S.Get(key)
	if err != nil {
		return err
	}
	if v == nil {
		return fmt.Errorf("%s %w", key, ErrNotFound)
	}
	return json.Unmarshal(v, out)
}

func (r *Registry) put(key string, v interface{}) error {
	b, err := json.Marshal(v)
	if err != nil {
		return err
	}
	return r.S.Put(key, b)
}
