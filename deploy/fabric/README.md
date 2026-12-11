# Chạy EduChain với mạng Hyperledger Fabric thật

Mặc định `blockchain-service` chạy `LEDGER_MODE=local`: sổ cái mô phỏng lưu trong PostgreSQL, áp dụng
**cùng quy tắc** với chaincode (BR05, BR06, BR08) để nhóm chạy thử nhanh. Khi demo blockchain thật,
làm theo các bước dưới (dùng `fabric-samples/test-network`, 2 tổ chức Org1/Org2, 1 orderer Raft).

> Lưu ý: mã chaincode Go (`chaincode/credreg`) mới được kiểm thử phần quy tắc (`go test ./registry/`);
> lớp `contract.go` cần tải thư viện `fabric-contract-api-go` khi build nên hãy chạy `go mod tidy` trước.

## 1. Chuẩn bị

```bash
# Fabric 2.5 + fabric-samples (cần Docker, Go >= 1.21)
curl -sSLO https://raw.githubusercontent.com/hyperledger/fabric/main/scripts/install-fabric.sh
chmod +x install-fabric.sh && ./install-fabric.sh --fabric-version 2.5.10 docker samples binary
cd fabric-samples/test-network
```

## 2. Dựng mạng và kênh `edu-channel`

```bash
./network.sh up createChannel -c edu-channel -ca
```

## 3. Triển khai chaincode `credreg`

```bash
(cd /duong-dan/educhain/chaincode/credreg && go mod tidy && go test ./registry/)
./network.sh deployCC -c edu-channel -ccn credreg \
  -ccp /duong-dan/educhain/chaincode/credreg -ccl go \
  -ccep "OR('Org1MSP.peer','Org2MSP.peer')"
```

Chính sách chứng thực ở đây là `OR` cho gọn khi chạy thử; báo cáo đề xuất `MAJORITY` cho môi trường thật
(`-ccep "AND('Org1MSP.peer','Org2MSP.peer')"` với 2 tổ chức).

Kiểm tra nhanh bằng CLI (đặt biến môi trường Org1 theo hướng dẫn của test-network):

```bash
H=$(printf 'thu' | sha256sum | cut -d' ' -f1)
peer chaincode invoke -o localhost:7050 --ordererTLSHostnameOverride orderer.example.com --tls \
  --cafile "$PWD/organizations/ordererOrganizations/example.com/orderers/orderer.example.com/msp/tlscacerts/tlsca.example.com-cert.pem" \
  -C edu-channel -n credreg \
  --peerAddresses localhost:7051 --tlsRootCertFiles "$PWD/organizations/peerOrganizations/org1.example.com/peers/peer0.org1.example.com/tls/ca.crt" \
  -c "{\"function\":\"AnchorBatch\",\"Args\":[\"11111111-2222-3333-4444-555555555555\",\"$H\",\"1\",\"[\\\"$H\\\"]\"]}"
peer chaincode query -C edu-channel -n credreg -c "{\"function\":\"QueryRecord\",\"Args\":[\"$H\"]}"
```

## 4. Trỏ Blockchain Service vào mạng

`blockchain-service` dùng danh tính `User1@org1.example.com` (Org1MSP). Gắn thư mục tổ chức Org1 vào container
và bật chế độ fabric, ví dụ thêm vào `deploy/docker-compose.yml`:

```yaml
  blockchain-service:
    environment:
      EDUCHAIN_LEDGER_MODE: fabric
      FABRIC_ORG1: /fabric/org1
      EDUCHAIN_FABRIC_PEER_ENDPOINT: host.docker.internal:7051
      EDUCHAIN_FABRIC_OVERRIDE_AUTHORITY: peer0.org1.example.com
    volumes:
      - /duong-dan/fabric-samples/test-network/organizations/peerOrganizations/org1.example.com:/fabric/org1:ro
    extra_hosts: ["host.docker.internal:host-gateway"]
```

Cơ sở đào tạo mẫu `HVM` đã được gán `Org1MSP`. Cơ sở thứ hai cần một tổ chức Fabric riêng
(ví dụ Org2MSP) và một danh tính riêng cho giao dịch của họ; bản chạy thử dùng chung danh tính Org1
cho Blockchain Service nên chaincode ghi `issuerMsp = Org1MSP` cho mọi giao dịch.

## 5. Dọn dẹp

```bash
./network.sh down
```
