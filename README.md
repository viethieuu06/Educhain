# EduChain – Hệ thống xác minh văn bằng điện tử dựa trên Blockchain và kiến trúc Microservices

Mã nguồn minh họa cho đồ án môn Phân tích thiết kế hệ thống (Học viện Kỹ thuật Mật mã).
Bản này chạy được đủ các quy trình QT01–QT06 và 20 use case đã phân tích trong báo cáo: nhập danh sách tốt nghiệp,
phê duyệt, ký số PAdES, ghi giá trị băm lên sổ cái, xác minh theo mã, theo tệp PDF và theo liên kết
chia sẻ, ví văn bằng, thu hồi, đính chính, API xác minh hàng loạt, nhật ký và thống kê.

## Cấu trúc thư mục

```
educhain/
├── pom.xml                      Maven đa module (Java 21, Spring Boot 3.3)
├── shared-contracts/            Sự kiện Kafka, bảo mật JWT dùng chung, xử lý lỗi, tiện ích băm
├── gateway/                     API Gateway (Spring Cloud Gateway, giới hạn tần suất bằng Redis)
├── services/
│   ├── identity-service/        Đăng nhập, JWT, TOTP, tài khoản (UC01, UC02)
│   ├── institution-service/     Hồ sơ cơ sở đào tạo, MSP, chứng thư (QT01, UC03)
│   ├── credential-service/      Mẫu, đợt cấp, văn bằng, thu hồi, đính chính (UC04–UC08, UC12, UC17)
│   ├── signing-service/         Khóa ký và chữ ký số PAdES (PDFBox + BouncyCastle)
│   ├── blockchain-service/      Cây Merkle, ghi/đọc sổ cái (Fabric hoặc mô phỏng)
│   ├── verification-service/    Xác minh theo mã, tệp, liên kết, API hàng loạt (UC13–UC16, UC19)
│   ├── wallet-service/          Ví văn bằng, liên kết chia sẻ có thời hạn (UC09–UC11)
│   ├── storage-service/         Lưu tệp PDF (MinIO, hoặc thư mục cục bộ khi chạy thử)
│   ├── notification-service/    Gửi email theo sự kiện
│   └── audit-service/           Nhật ký chỉ ghi thêm có chuỗi băm (UC18)
├── chaincode/credreg/           Smart contract CredentialRegistry (Go, Hyperledger Fabric 2.5)
├── frontend/                    Next.js: cổng xác minh, cổng quản trị, ví văn bằng
├── deploy/
│   ├── docker-compose.yml       Toàn bộ hệ thống + PostgreSQL, Kafka, Redis, MinIO, Mailpit
│   └── fabric/README.md         Hướng dẫn chạy với mạng Fabric thật
└── tools/
    ├── smoke_test.py            Kiểm thử đầu–cuối 49 bước qua API Gateway
    └── totp.py                  In mã OTP cho tài khoản ký duyệt khi demo
```

## Chạy bằng Docker (khuyến nghị)

Cần: JDK 21, Maven 3.9+, Docker Desktop (khoảng 6 GB RAM cho Docker).

```bash
mvn -DskipTests package                         # build 11 tệp app.jar
docker compose -f deploy/docker-compose.yml up --build
```

Lần đầu mất vài phút để tải image và khởi động. Sau đó mở:

| Địa chỉ | Nội dung |
|---|---|
| http://localhost:3000 | Giao diện (cổng xác minh công khai, đăng nhập) |
| http://localhost:8080 | API Gateway |
| http://localhost:8025 | Mailpit: hộp thư nhận mọi email hệ thống gửi (mật khẩu tạm của người học…) |
| http://localhost:9001 | MinIO console (educhain / educhain-secret) |

Mặc định Blockchain Service chạy `LEDGER_MODE=local`: sổ cái mô phỏng trong PostgreSQL, áp dụng đúng
các quy tắc của chaincode (không ghi trùng hash, chỉ tổ chức phát hành được thu hồi, thu hồi không hoàn tác).
Để chạy với Hyperledger Fabric thật, xem `deploy/fabric/README.md`.

## Tài khoản mẫu

| Tên đăng nhập | Mật khẩu | Vai trò |
|---|---|---|
| `admin` | `Admin@123` | Quản trị hệ thống |
| `canbo.hvm` | `Canbo@123` | Cán bộ đào tạo, Học viện Kỹ thuật mật mã (mã HVM, Org1MSP) |
| `lanhdao.hvm` | `Lanhdao@123` | Lãnh đạo ký duyệt, cần OTP |

Mã OTP của `lanhdao.hvm`: thêm khóa `JBSWY3DPEHPK3PXP` vào Google Authenticator, hoặc chạy
`python3 tools/totp.py`. Mỗi mã chỉ dùng được **một lần**, nên nếu vừa dùng mã để đăng nhập thì phải
đợi mã kế tiếp (tối đa 30 giây) mới phát hành hoặc thu hồi được.

Tài khoản người học được tạo tự động khi văn bằng đầu tiên được phát hành: tên đăng nhập là mã sinh viên,
mật khẩu tạm gửi qua email (xem trong Mailpit).

## Kịch bản demo gợi ý (khoảng 10 phút)

1. Đăng nhập `canbo.hvm` → **Đợt cấp văn bằng** → **Nhập danh sách tốt nghiệp**, dùng tệp mẫu
   `frontend/public/mau-danh-sach.csv` (nút "Tải tệp mẫu"). Thử thêm một dòng sai để thấy báo lỗi theo dòng.
2. Mở đợt cấp, **Xem trước** một văn bằng (bản nháp có hình mờ), sửa một trường, rồi **Trình phê duyệt**.
3. Đăng nhập `lanhdao.hvm` (kèm OTP) ở cửa sổ ẩn danh → **Phê duyệt** → **Ký số và phát hành** (OTP mới).
   Thanh tiến độ hiển thị số văn bằng đã ký; khi xong, đợt cấp có Merkle root và mã giao dịch.
4. Mở http://localhost:3000, nhập mã xác minh của một văn bằng → phiếu **Văn bằng hợp lệ** kèm con dấu.
   Mở "Bằng chứng kỹ thuật" để xem hash, mã giao dịch, bằng chứng Merkle.
5. Tải tệp PDF đã ký (nút "Mở bản đã ký"), xác minh theo tệp → hợp lệ. Sửa vài byte trong tệp
   (hoặc lưu lại bằng trình sửa PDF) rồi xác minh lại → **Tệp đã bị chỉnh sửa**.
6. Lấy mật khẩu tạm trong Mailpit, đăng nhập người học → đổi mật khẩu → **Tạo liên kết chia sẻ** (QR),
   mở liên kết ở trình duyệt khác, rồi **Thu hồi liên kết** và mở lại để thấy liên kết hết hiệu lực.
7. Người học gửi **yêu cầu đính chính** họ tên → cán bộ chấp nhận (nhập số hiệu mới) → đợt cấp thay thế đi qua
   phê duyệt và phát hành → mã cũ báo **Đã được thay thế**, có liên kết sang văn bằng mới.
8. Cán bộ **Tra cứu văn bằng** → **Đề nghị thu hồi** → lãnh đạo **Duyệt thu hồi** (OTP) → xác minh lại → **Đã thu hồi**.
9. `admin` → **Khách hàng API** cấp khóa, chạy lệnh curl hiển thị trên màn hình; **Nhật ký hệ thống** →
   **Kiểm tra toàn vẹn** chuỗi băm.

## Kiểm thử

```bash
mvn test                                         # 34 unit test Java
cd chaincode/credreg && go test ./registry/      # 7 test quy tắc chaincode
python3 tools/smoke_test.py                      # 49 bước đầu–cuối, cần hệ thống đang chạy và Mailpit
```

Kiểm thử đầu–cuối đi qua các quy trình QT02–QT06 cùng các trường hợp âm: chưa đăng nhập (401), sai vai trò (403),
OTP sai, tệp nhập lỗi, sửa sau khi trình, tệp PDF bị sửa, xem văn bằng của người khác, thời hạn chia sẻ
quá 30 ngày (BR09), liên kết đã thu hồi (410), thiếu số quyết định thu hồi (BR07), thu hồi lần hai (BR08), sai khóa API (401), vượt hạn mức (429).

## Ánh xạ use case → API

Số hiệu use case, quy trình (QT) và quy tắc nghiệp vụ (BR) theo đúng chương 3 của báo cáo.

| Use case | API (qua Gateway) | Vai trò |
|---|---|---|
| UC01 Đăng nhập | `POST /api/auth/login`, `/refresh`, `/change-password` | Mọi người dùng |
| UC02 Quản lý tài khoản và phân quyền | `GET/POST /api/users`, `PATCH /api/users/{id}/status` | ADMIN |
| UC03 Quản lý cơ sở đào tạo (QT01) | `POST /api/institutions/register`, `GET /api/institutions`, `POST /{id}/approve`, `/request-info`, `/suspend` | Công khai / ADMIN |
| UC04 Quản lý API key đối tác | `GET/POST /api/admin/api-clients`, `PATCH /{id}` | ADMIN |
| UC05 Quản lý mẫu văn bằng | `GET/POST /api/templates` | OFFICER |
| UC06 Import dữ liệu tốt nghiệp | `POST /api/batches/import` (multipart, .xlsx/.csv) | OFFICER |
| UC07 Tạo, sửa văn bằng nháp | `GET /api/credentials/{id}/preview`, `PUT/DELETE /api/credentials/{id}` | OFFICER |
| UC08 Gửi duyệt đợt cấp bằng | `POST /api/batches/{id}/submit` | OFFICER |
| UC09 Phê duyệt, từ chối đợt | `POST /api/batches/{id}/decision` `{approve, reason}` | SIGNER |
| UC10 Ký số và phát hành | `POST /api/batches/{id}/issue` `{otp}` → 202; `POST /{id}/retry` | SIGNER |
| UC11 Thu hồi văn bằng (QT04) | `POST /api/revocations` `{credentialId, reasonCode, reasonText, decisionNo}`, `POST /api/revocations/{id}/decision` `{approve, otp}` | OFFICER / SIGNER |
| UC12 Chỉnh sửa, cấp lại văn bằng (QT05) | `GET /api/corrections`, `POST /{id}/accept` `{newSerialNo, newRegistryNo}`, `/reject` | OFFICER |
| UC13 Xem và tải văn bằng | `GET /api/wallet/credentials`, `/{id}/file` | HOLDER |
| UC14 Tạo link, mã QR chia sẻ (QT06) | `POST/GET /api/wallet/share-links`, `DELETE /{id}` | HOLDER |
| UC15 Gửi yêu cầu chỉnh sửa | `POST/GET /api/wallet/corrections` | HOLDER |
| UC16 Xác minh bằng mã, mã QR (QT03) | `GET /api/verify/code/{code}`, `GET /api/verify/share/{token}` | Công khai |
| UC17 Xác minh bằng tệp (QT03) | `POST /api/verify/file` (multipart) | Công khai |
| UC18 Xác minh qua API | `POST /api/v1/verify/bulk` + header `X-API-Key` | Hệ thống đối tác |
| UC19 Xem nhật ký kiểm toán | `GET /api/audit`, `GET /api/audit/verify-chain` | ADMIN, SIGNER |
| UC20 Thống kê, báo cáo | `GET /api/stats`, `GET /api/admin/verification-stats` | ADMIN, OFFICER, SIGNER |

## Khác biệt so với thiết kế trong báo cáo

Để bản chạy thử gọn và chạy được trên máy sinh viên, nhóm đơn giản hóa một số điểm. Nên nêu rõ khi bảo vệ:

| Thiết kế trong báo cáo | Bản cài đặt | Lý do |
|---|---|---|
| Keycloak cấp OAuth2/OIDC | Identity Service tự cấp JWT HS256 (truy cập 15 phút, làm mới 8 giờ), TOTP RFC 6238 | Bớt một thành phần nặng; cấu trúc claim giữ nguyên |
| gRPC giữa các service | REST nội bộ `/internal/**` | Dễ đọc, dễ gỡ lỗi |
| mTLS giữa các service | Header `X-Internal-Token`; Gateway không định tuyến và luôn xóa header này | Không cần PKI nội bộ khi demo |
| Khóa ký trong HSM/Vault | Tệp PKCS#12 cho từng cơ sở đào tạo (ECDSA P-256), giao diện `KeyProvider` để thay bằng HSM | Không có HSM |
| Nhật ký trên Elasticsearch | PostgreSQL, trigger chặn UPDATE/DELETE, thêm chuỗi băm phát hiện sửa xóa | Ít tài nguyên hơn, chứng minh tính bất biến rõ hơn |
| Mạng Fabric luôn bật | Chế độ `local` mặc định, chế độ `fabric` dùng Fabric Gateway SDK | Fabric cần cấu hình riêng |
| Ba ứng dụng giao diện | Một ứng dụng Next.js gồm ba khu vực `/verify`, `/admin`, `/wallet` | Ít mã lặp |
| CAPTCHA cổng công khai | Chỉ giới hạn tần suất theo IP tại Gateway (khoảng 30 lượt/phút) | Không cần dịch vụ CAPTCHA bên ngoài |
| Đường dẫn tải có thời hạn (UC13) | Tải tệp trực tiếp qua phiên đăng nhập của người học | Không cần presigned URL |
| Báo cáo xác minh PDF (UC16, UC17) | Trang kết quả có bản in, lưu PDF bằng hộp thoại in của trình duyệt | Không cần thư viện sinh báo cáo |

Báo cáo đã được cập nhật cho khớp các điểm trên. Phần **bổ sung** so với bản thiết kế ban đầu: chủ đề Kafka `credential.issued` (tự tạo tài khoản người học) và
`audit.events`; chống dùng lại mã OTP; khóa tài khoản sau 5 lần sai mật khẩu hoặc OTP; Merkle proof cho từng
văn bằng; chế độ lưu tệp cục bộ cho Storage Service; CI bằng GitHub Actions (`.github/workflows/ci.yml`).

## Chạy từng service không dùng Docker

Mỗi service là một ứng dụng Spring Boot với cổng mặc định 8081–8090 (Gateway 8080). Cần PostgreSQL
(tạo CSDL bằng `deploy/postgres/init.sql`), Kafka ở `localhost:9092`, Redis ở `localhost:6379` và một máy chủ
SMTP ở cổng 1025. Đặt `EDUCHAIN_STORAGE_MODE=local` để không cần MinIO.

```bash
java -jar services/identity-service/target/app.jar
cd frontend && npm install && npm run dev        # http://localhost:3000, chuyển /api tới localhost:8080
```

## Lưu ý bảo mật

Các bí mật trong `docker-compose.yml` (khóa JWT, token nội bộ, mật khẩu CSDL, khóa TOTP mẫu) chỉ dùng để demo.
Khi triển khai thật phải đặt lại qua biến môi trường `JWT_SECRET`, `INTERNAL_TOKEN`, và xóa tài khoản mẫu.
