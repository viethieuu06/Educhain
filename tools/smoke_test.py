#!/usr/bin/env python3
"""
Kiem thu dau-cuoi EduChain qua API Gateway (QT02-QT06, UC01-UC20).
Yeu cau: he thong dang chay (docker compose hoac tung service), Python 3 + requests.
    python3 tools/smoke_test.py [--gateway http://localhost:8080] [--mails /duong/dan/mails.txt]
Mat khau tam cua nguoi hoc duoc doc tu hop thu: mailpit (http://localhost:8025) hoac tep --mails.
"""
import argparse, base64, hashlib, hmac, io, json, re, struct, sys, time
import requests

p = argparse.ArgumentParser()
p.add_argument("--gateway", default="http://localhost:8080")
p.add_argument("--mails", help="tep thu do SMTP gia ghi ra (khi khong dung mailpit)")
p.add_argument("--mailpit", default="http://localhost:8025")
args = p.parse_args()
G = args.gateway
SIGNER_SECRET = "JBSWY3DPEHPK3PXP"   # khoa TOTP mau cua lanhdao.hvm (educhain.demo.signer-totp-secret)
passed, failed = 0, 0


def check(name, cond, detail=""):
    global passed, failed
    if cond:
        passed += 1
        print(f"  [OK]   {name}")
    else:
        failed += 1
        print(f"  [FAIL] {name} {detail}")


def totp(secret, t=None):
    key = base64.b32decode(secret)
    counter = int((t or time.time()) // 30)
    h = hmac.new(key, struct.pack(">Q", counter), hashlib.sha1).digest()
    o = h[-1] & 0x0F
    return "%06d" % ((struct.unpack(">I", h[o:o + 4])[0] & 0x7FFFFFFF) % 1000000)


last_step = [0]


def fresh_otp():
    """Moi ma OTP chi dung mot lan: cho sang buoc 30 giay moi neu can."""
    while int(time.time() // 30) <= last_step[0]:
        time.sleep(1)
    last_step[0] = int(time.time() // 30)
    return totp(SIGNER_SECRET)


def login(user, pw, otp=None):
    body = {"username": user, "password": pw}
    if otp:
        body["otp"] = otp
    r = requests.post(f"{G}/api/auth/login", json=body)
    r.raise_for_status()
    return {"Authorization": "Bearer " + r.json()["accessToken"]}


def wait_batch(h, bid, want="ISSUED", timeout=120):
    end = time.time() + timeout
    while time.time() < end:
        b = requests.get(f"{G}/api/batches/{bid}", headers=h).json()
        if b["status"] in (want, "FAILED"):
            return b
        time.sleep(2)
    return b


def read_mails():
    if args.mails:
        return open(args.mails, encoding="utf8", errors="replace").read()
    out = []
    for m in requests.get(f"{args.mailpit}/api/v1/messages").json().get("messages", []):
        out.append(requests.get(f"{args.mailpit}/api/v1/message/{m['ID']}").json().get("Text", ""))
    return "\n".join(out)


print("== Xac thuc va phan quyen")
r = requests.get(f"{G}/api/batches")
check("Chua dang nhap -> 401", r.status_code == 401, r.status_code)
officer = login("canbo.hvm", "Canbo@123")
r = requests.post(f"{G}/api/auth/login", json={"username": "lanhdao.hvm", "password": "Lanhdao@123"})
check("Lanh dao dang nhap thieu OTP -> OTP_REQUIRED", r.status_code == 401 and r.json().get("code") == "OTP_REQUIRED")
signer = login("lanhdao.hvm", "Lanhdao@123", fresh_otp())
admin = login("admin", "Admin@123")
r = requests.get(f"{G}/internal/credentials/by-code/AAAA", headers=officer)
check("Endpoint /internal khong lo ra qua gateway", r.status_code in (401, 403, 404), r.status_code)

print("== QT02/UC06: nhap danh sach tot nghiep")
suffix = str(int(time.time()))[-6:]
students = [(f"AT{suffix}{i}", name, f"sv{i}.{suffix}@example.com") for i, name in
            enumerate(["Nguyễn Văn An", "Trần Thị Bình", "Lê Hoàng Cường"], 1)]
header = "Mã SV,Họ tên,Ngày sinh,Email,Ngành,Xếp loại,Năm tốt nghiệp,Số hiệu,Số vào sổ\n"
rows = "".join(f"{c},{n},15/0{i}/2003,{e},An toàn thông tin,Giỏi,2025,KS{suffix}-{i},{suffix}/{i}\n"
               for i, (c, n, e) in enumerate(students, 1))
bad = header + "X,Nguyễn A,31/02/2003,sai,ATTT,Tốt,2025,S1,1\n"
form = {"templateCode": "KS", "decisionNo": f"{suffix}/QĐ-HVM", "decisionDate": time.strftime("%Y-%m-%d")}
r = requests.post(f"{G}/api/batches/import", headers=officer, data=form,
                  files={"file": ("ds.csv", bad.encode(), "text/csv")})
check("Tep loi -> 422 kem loi theo dong", r.status_code == 422 and len(r.json().get("errors", [])) >= 3, r.text[:200])
r = requests.post(f"{G}/api/batches/import", headers=officer, data=form,
                  files={"file": ("ds.csv", (header + rows).encode(), "text/csv")})
check("Nhap 3 van bang -> 201", r.status_code == 201, r.text[:300])
batch = r.json()
bid = batch["id"]
detail = requests.get(f"{G}/api/batches/{bid}", headers=officer).json()
creds = detail["credentials"]
check("Dot cap co 3 van bang DRAFT", len(creds) == 3 and all(c["status"] == "DRAFT" for c in creds))

print("== UC07: xem truoc va chinh sua")
r = requests.get(f"{G}/api/credentials/{creds[0]['id']}/preview", headers=officer)
check("Ban xem truoc la PDF", r.status_code == 200 and r.content[:4] == b"%PDF", r.status_code)
r = requests.put(f"{G}/api/credentials/{creds[2]['id']}", headers=officer, json={"major": "Công nghệ thông tin"})
check("Sua nganh dao tao", r.status_code == 200 and r.json()["major"] == "Công nghệ thông tin", r.text[:200])

print("== UC08, UC09: trinh duyet va phe duyet")
r = requests.post(f"{G}/api/batches/{bid}/decision", headers=officer, json={"approve": True})
check("Can bo khong duoc phe duyet -> 403", r.status_code == 403, r.status_code)
r = requests.post(f"{G}/api/batches/{bid}/submit", headers=officer)
check("Trinh duyet", r.status_code == 200 and r.json()["status"] == "PENDING_APPROVAL", r.text[:200])
r = requests.put(f"{G}/api/credentials/{creds[0]['id']}", headers=officer, json={"major": "X"})
check("Khong sua duoc sau khi trinh", r.status_code == 409, r.status_code)
r = requests.post(f"{G}/api/batches/{bid}/decision", headers=signer, json={"approve": True})
check("Lanh dao phe duyet", r.status_code == 200 and r.json()["status"] == "APPROVED", r.text[:200])

print("== UC10: ky so va ghi so cai")
r = requests.post(f"{G}/api/batches/{bid}/issue", headers=signer, json={"otp": "000000"})
check("OTP sai -> 401", r.status_code == 401, r.status_code)
r = requests.post(f"{G}/api/batches/{bid}/issue", headers=signer, json={"otp": fresh_otp()})
check("Phat hanh -> 202", r.status_code == 202, r.text[:200])
b = wait_batch(signer, bid)
check("Dot cap ISSUED, co Merkle root va txId", b["status"] == "ISSUED" and b["merkleRoot"] and b["txIds"],
      json.dumps(b)[:300])
creds = b.get("credentials") or requests.get(f"{G}/api/batches/{bid}", headers=signer).json()["credentials"]
check("Moi van bang ISSUED co hash", all(c["status"] == "ISSUED" and len(c["sha256Hash"]) == 64 for c in creds))
c0, c1 = creds[0], creds[1]

print("== QT03/UC16-17: xac minh")
r = requests.get(f"{G}/api/verify/code/{c0['verifyCode']}")
v = r.json()
check("Xac minh theo ma -> VALID", v.get("result") == "VALID", json.dumps(v)[:300])
check("Co bang chung Merkle hop le tren so cai", v.get("ledger", {}).get("merkleProofValid") is True)
check("Khong lo email nguoi hoc", "email" not in v.get("credential", {}))
r = requests.get(f"{G}/api/verify/code/ZZZZ2222ZZZZ")
check("Ma khong ton tai -> NOT_FOUND", r.json().get("result") == "NOT_FOUND")
pdf = requests.get(f"{G}/api/credentials/{c0['id']}/file", headers=officer).content
check("Tep van bang da ky", pdf[:4] == b"%PDF" and hashlib.sha256(pdf).hexdigest() == c0["sha256Hash"])
v = requests.post(f"{G}/api/verify/file", files={"file": ("vb.pdf", pdf, "application/pdf")}).json()
sig = v.get("signature", {})
check("Xac minh theo tep -> VALID, chu ky hop le, chung thu dung CSDT",
      v.get("result") == "VALID" and sig.get("valid") and sig.get("trustedSigner") and sig.get("coversWholeFile"),
      json.dumps(v)[:400])
tampered = pdf.replace(b"/Producer", b"/Producxr", 1) if b"/Producer" in pdf else pdf + b"\n% sua doi\n"
v = requests.post(f"{G}/api/verify/file", files={"file": ("vb.pdf", tampered, "application/pdf")}).json()
check("Tep bi sua -> TAMPERED", v.get("result") == "TAMPERED", json.dumps(v)[:300])

print("== QT06/UC13-14: vi van bang va chia se")
time.sleep(5)
mails = read_mails()
m = re.search(r"Tên đăng nhập: " + students[0][0] + r"\s+Mật khẩu tạm: (\S+)", mails)
check("Nguoi hoc nhan email tai khoan", m is not None)
if m:
    holder = login(students[0][0], m.group(1))
    wl = requests.get(f"{G}/api/wallet/credentials", headers=holder).json()
    check("Vi co dung 1 van bang cua nguoi hoc", len(wl) == 1 and wl[0]["id"] == c0["id"], json.dumps(wl)[:200])
    r = requests.get(f"{G}/api/wallet/credentials/{c1['id']}/file", headers=holder)
    check("Khong tai duoc van bang cua nguoi khac", r.status_code == 404, r.status_code)
    r = requests.post(f"{G}/api/wallet/share-links", headers=holder, json={"credentialId": c0["id"], "days": 40})
    check("Thoi han chia se 40 ngay -> 400 (BR09)", r.status_code == 400, r.status_code)
    r = requests.post(f"{G}/api/wallet/share-links", headers=holder, json={"credentialId": c0["id"], "days": 7})
    link = r.json()
    check("Tao lien ket chia se", r.status_code == 201 and link.get("token"), r.text[:200])
    v = requests.get(f"{G}/api/verify/share/{link['token']}").json()
    check("Xac minh qua lien ket -> VALID", v.get("result") == "VALID", json.dumps(v)[:200])
    requests.delete(f"{G}/api/wallet/share-links/{link['id']}", headers=holder)
    r = requests.get(f"{G}/api/verify/share/{link['token']}")
    check("Lien ket da thu hoi -> 410", r.status_code == 410, r.status_code)

    print("== QT05/UC15, UC12: chinh sua va cap lai")
    r = requests.post(f"{G}/api/wallet/corrections", headers=holder, json={
        "credentialId": c0["id"], "fieldName": "fullName", "requestedValue": "Nguyễn Văn Ân",
        "explanation": "Sai dấu trong họ tên so với giấy khai sinh"})
    check("Nguoi hoc gui yeu cau dinh chinh", r.status_code == 201, r.text[:200])
    corr = r.json()
    r = requests.post(f"{G}/api/corrections/{corr['id']}/accept", headers=officer,
                      json={"newSerialNo": f"KS{suffix}-1A", "newRegistryNo": f"{suffix}/1A", "note": "Đồng ý"})
    check("Can bo chap nhan -> tao dot cap moi", r.status_code == 200 and r.json().get("newBatchId"), r.text[:200])
    nb = r.json()["newBatchId"]
    requests.post(f"{G}/api/batches/{nb}/submit", headers=officer)
    requests.post(f"{G}/api/batches/{nb}/decision", headers=signer, json={"approve": True})
    requests.post(f"{G}/api/batches/{nb}/issue", headers=signer, json={"otp": fresh_otp()})
    b2 = wait_batch(signer, nb)
    check("Van bang thay the ISSUED", b2["status"] == "ISSUED", json.dumps(b2)[:300])
    time.sleep(3)
    v = requests.get(f"{G}/api/verify/code/{c0['verifyCode']}").json()
    check("Van bang cu -> REPLACED kem ma van bang moi",
          v.get("result") == "REPLACED" and v.get("credential", {}).get("replacedByCode"), json.dumps(v)[:300])
    newc = b2["credentials"][0]
    v = requests.get(f"{G}/api/verify/code/{newc['verifyCode']}").json()
    check("Van bang moi VALID voi ho ten da dinh chinh",
          v.get("result") == "VALID" and v["credential"]["fullName"] == "Nguyễn Văn Ân", json.dumps(v)[:300])

print("== QT04/UC11: thu hoi")
v = requests.get(f"{G}/api/verify/code/{c1['verifyCode']}").json()   # nap cache truoc
r = requests.post(f"{G}/api/revocations", headers=officer, json={
    "credentialId": c1["id"], "reasonCode": "FRAUD", "reasonText": "Phát hiện gian lận hồ sơ tốt nghiệp"})
check("Thieu so quyet dinh thu hoi -> 400 (BR07)", r.status_code == 400, r.status_code)
r = requests.post(f"{G}/api/revocations", headers=officer, json={
    "credentialId": c1["id"], "reasonCode": "FRAUD", "reasonText": "Phát hiện gian lận hồ sơ tốt nghiệp", "decisionNo": f"{suffix}/QĐ-TH"})
check("Can bo de nghi thu hoi", r.status_code == 201, r.text[:200])
rev = r.json()
r = requests.post(f"{G}/api/revocations/{rev['id']}/decision", headers=signer, json={"approve": True, "otp": fresh_otp()})
check("Lanh dao duyet thu hoi (ghi so cai)", r.status_code == 200 and r.json()["status"] == "APPROVED", r.text[:300])
time.sleep(3)
v = requests.get(f"{G}/api/verify/code/{c1['verifyCode']}").json()
check("Xac minh sau thu hoi -> REVOKED (cache da xoa)", v.get("result") == "REVOKED", json.dumps(v)[:300])
r = requests.post(f"{G}/api/revocations", headers=officer, json={
    "credentialId": c1["id"], "reasonCode": "ERROR", "reasonText": "Thu hồi lần hai để kiểm tra", "decisionNo": "1/QĐ"})
check("Khong thu hoi lan hai (BR08)", r.status_code == 409, r.status_code)

print("== UC04, UC18: API xac minh hang loat")
r = requests.post(f"{G}/api/admin/api-clients", headers=admin, json={"name": "Công ty ABC", "dailyLimit": 10})
key = r.json().get("apiKey")
check("ADMIN cap khoa API", r.status_code == 200 and key, r.text[:200])
body = {"items": [{"code": creds[2]["verifyCode"]}, {"code": c1["verifyCode"]}, {"hash": "0" * 64}]}
r = requests.post(f"{G}/api/v1/verify/bulk", headers={"X-API-Key": key}, json=body)
res = [x["result"] for x in r.json().get("results", [])]
check("Ket qua hang loat VALID/REVOKED/NOT_FOUND", res == ["VALID", "REVOKED", "NOT_FOUND"], r.text[:300])
r = requests.post(f"{G}/api/v1/verify/bulk", headers={"X-API-Key": "sai"}, json=body)
check("Sai khoa -> 401", r.status_code == 401, r.status_code)
for _ in range(3):
    r = requests.post(f"{G}/api/v1/verify/bulk", headers={"X-API-Key": key}, json=body)
check("Vuot han muc ngay -> 429", r.status_code == 429, r.status_code)

print("== UC19, UC20: nhat ky va thong ke")
time.sleep(3)
a = requests.get(f"{G}/api/audit", headers=signer).json()
actions = {x["action"] for x in a.get("items", [])}
check("Nhat ky co cac thao tac chinh", {"IMPORT_BATCH", "APPROVE_BATCH", "REVOKE_CREDENTIAL"} <= actions, sorted(actions))
r = requests.get(f"{G}/api/audit", headers=officer)
check("Can bo khong xem nhat ky -> 403", r.status_code == 403, r.status_code)
ch = requests.get(f"{G}/api/audit/verify-chain", headers=admin).json()
check("Chuoi bam nhat ky toan ven", ch.get("intact") is True and ch.get("entries", 0) > 0, ch)
s = requests.get(f"{G}/api/stats", headers=signer).json()
check("Thong ke van bang", s.get("credentialsByStatus", {}).get("ISSUED", 0) >= 2, s.get("credentialsByStatus"))
s = requests.get(f"{G}/api/admin/verification-stats", headers=admin).json()
check("Thong ke xac minh", s.get("total", 0) >= 5, s)

print(f"\nKet qua: {passed} dat, {failed} khong dat")
sys.exit(1 if failed else 0)
