package main

import (
	"encoding/json"
	"fmt"
	"time"

	"github.com/educhain/credreg/registry"
	"github.com/hyperledger/fabric-contract-api-go/contractapi"
)

// CredentialRegistry la smart contract ghi nhan van bang (muc 5.3.2). Moi quy tac nam trong goi registry;
// lop nay chi lay MSP ID cua ben goi tu chung thu giao dich va thoi diem giao dich.
type CredentialRegistry struct {
	contractapi.Contract
}

type stubStore struct {
	ctx contractapi.TransactionContextInterface
}

func (s stubStore) Get(k string) ([]byte, error) { return s.ctx.GetStub().GetState(k) }
func (s stubStore) Put(k string, v []byte) error { return s.ctx.GetStub().PutState(k, v) }

func newRegistry(ctx contractapi.TransactionContextInterface) (*registry.Registry, error) {
	msp, err := ctx.GetClientIdentity().GetMSPID()
	if err != nil {
		return nil, fmt.Errorf("cannot read caller MSP: %w", err)
	}
	ts, err := ctx.GetStub().GetTxTimestamp()
	if err != nil {
		return nil, err
	}
	now := time.Unix(ts.Seconds, int64(ts.Nanos)).UTC().Format(time.RFC3339)
	return &registry.Registry{S: stubStore{ctx}, Caller: msp, Now: now}, nil
}

func parseHashes(hashesJSON string) ([]string, error) {
	var hs []string
	if err := json.Unmarshal([]byte(hashesJSON), &hs); err != nil {
		return nil, fmt.Errorf("hashes must be a JSON array of strings: %w", err)
	}
	return hs, nil
}

// AnchorBatch ghi dot cap (Merkle root) va lo hash dau tien.
func (c *CredentialRegistry) AnchorBatch(ctx contractapi.TransactionContextInterface, batchID, merkleRoot string, total int, hashesJSON string) error {
	r, err := newRegistry(ctx)
	if err != nil {
		return err
	}
	hs, err := parseHashes(hashesJSON)
	if err != nil {
		return err
	}
	if err := r.AnchorBatch(batchID, merkleRoot, total, hs); err != nil {
		return err
	}
	return ctx.GetStub().SetEvent("BatchAnchored", []byte(fmt.Sprintf(`{"batchId":%q,"merkleRoot":%q}`, batchID, merkleRoot)))
}

// AppendHashes ghi them lo hash (dot lon hon 200 van bang).
func (c *CredentialRegistry) AppendHashes(ctx contractapi.TransactionContextInterface, batchID, hashesJSON string) error {
	r, err := newRegistry(ctx)
	if err != nil {
		return err
	}
	hs, err := parseHashes(hashesJSON)
	if err != nil {
		return err
	}
	return r.AppendHashes(batchID, hs)
}

// Revoke thu hoi van bang (BR06, BR08).
func (c *CredentialRegistry) Revoke(ctx contractapi.TransactionContextInterface, hash, reasonCode string) error {
	r, err := newRegistry(ctx)
	if err != nil {
		return err
	}
	if err := r.Revoke(hash, reasonCode); err != nil {
		return err
	}
	return ctx.GetStub().SetEvent("CredentialRevoked", []byte(fmt.Sprintf(`{"hash":%q,"reasonCode":%q}`, hash, reasonCode)))
}

// Replace danh dau van bang cu da bi thay the boi van bang dinh chinh.
func (c *CredentialRegistry) Replace(ctx contractapi.TransactionContextInterface, oldHash, newHash string) error {
	r, err := newRegistry(ctx)
	if err != nil {
		return err
	}
	return r.Replace(oldHash, newHash)
}

// QueryRecord tra ve ban ghi CRED_<hash>.
func (c *CredentialRegistry) QueryRecord(ctx contractapi.TransactionContextInterface, hash string) (*registry.Record, error) {
	r, err := newRegistry(ctx)
	if err != nil {
		return nil, err
	}
	return r.QueryRecord(hash)
}

// QueryBatch tra ve ban ghi BATCH_<batchId>.
func (c *CredentialRegistry) QueryBatch(ctx contractapi.TransactionContextInterface, batchID string) (*registry.Batch, error) {
	r, err := newRegistry(ctx)
	if err != nil {
		return nil, err
	}
	return r.QueryBatch(batchID)
}
