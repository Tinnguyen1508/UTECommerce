# UTECommerce

Ứng dụng marketplace bán tài nguyên số, có cửa hàng, giỏ hàng, thanh toán demo, license, tải file riêng tư, affiliate, yêu cầu vai trò, duyệt sản phẩm, lead magnet và dashboard quản trị.

## Chạy trên Windows

### Yêu cầu

- JDK 21 trở lên (đã kiểm tra bằng JDK 25).
- PostgreSQL đang chạy ở `localhost:5432`.
- Database `utecommerce` đã được tạo.

### Khởi động

1. Mở PowerShell tại thư mục project.
2. Tạo file `.env` từ mẫu và đặt mật khẩu PostgreSQL:

   ```powershell
   Copy-Item .env.example .env
   notepad .env
   ```

   Sửa `DB_PASSWORD` theo máy của bạn. Để đăng ký tài khoản local, chạy Mailpit tại `localhost:1025`; để nhận email thật, điền cấu hình SMTP của nhà cung cấp và đặt `APP_PUBLIC_BASE_URL` thành domain HTTPS.

3. Chạy ứng dụng:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

4. Mở <http://localhost:8080>.

Flyway tự tạo/cập nhật schema. Khi khởi động lần đầu, ứng dụng thêm dữ liệu demo nếu các bảng đã migrate và tài khoản tương ứng chưa tồn tại. Khóa Ed25519 được tạo và lưu ổn định trong thư mục `PRIVATE_STORAGE_DIR` (mặc định `D:/utecommerce_private_files`), bên ngoài web root.

### Tài khoản demo

Mật khẩu chung: `Demo@123`

| Vai trò | Email | Khu vực |
| --- | --- | --- |
| Khách mua | `buyer@utecommerce.local` | Store, cart, orders, licenses |
| Tác giả | `author@utecommerce.local` | `/author/products` |
| Affiliate | `affiliate@utecommerce.local` | `/affiliate` |
| Quản trị | `admin@utecommerce.local` | `/admin/reviews`, `/admin/roles`, `/admin/dashboard`, `/admin/licenses` |

## Demo luồng chính

1. Đăng nhập tài khoản buyer, mở sản phẩm, thêm vào giỏ và checkout.
2. Chọn thanh toán mô phỏng. Hệ thống ghi nhận giao dịch, cấp license có chữ ký Ed25519 và tạo thông báo.
3. Mở `/licenses`, kích hoạt thiết bị rồi tải ZIP. Tải yêu cầu đúng chủ sở hữu, đơn đã thanh toán và license còn hiệu lực.
4. Đăng nhập author, gửi sản phẩm kèm ZIP. Đăng nhập admin để duyệt; sản phẩm đã duyệt xuất hiện trong cửa hàng.
5. Affiliate tạo link tại `/affiliate`; lượt click và đơn phát sinh được gắn theo mã affiliate.
6. `/admin/dashboard` hiển thị doanh thu, hoa hồng, tải, license, lead, funnel, nguồn truy cập và tín hiệu bảo mật.
7. Sản phẩm miễn phí có form nhận link tải theo token hết hạn; email gửi qua SMTP Mailpit nếu có, nếu không giao diện hiển thị link dự phòng.

Trên trang catalog và chi tiết sản phẩm, tác giả/người mua đã đăng nhập có thể chọn **Mua ngay** để tạo đơn cho riêng sản phẩm đó và mở QR SePay; hoặc **Thêm vào giỏ** rồi chọn một hay nhiều sản phẩm để checkout cùng lúc.

## Cấu hình tùy chọn

- **VNPay tự động:** sandbox dùng `VNPAY_MODE=sandbox`; production dùng `VNPAY_MODE=production`, live `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET`, cùng `VNPAY_PAY_URL` chính xác do VNPay cấp cho merchant. Production yêu cầu ứng dụng có domain HTTPS công khai. Đăng ký IPN `https://<domain>/api/payment/vnpay-ipn` và Return URL `https://<domain>/payment/vnpay-return` trong cấu hình merchant VNPay. Đơn hàng, license và doanh thu chỉ được cập nhật từ IPN đã xác thực chữ ký, merchant và số tiền; trang return tự chờ IPN. Không dùng localhost để nhận IPN. Tài liệu: [VNPay payment integration](https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html), [VNPay hash algorithm](https://sandbox.vnpayment.vn/apis/docs/chuyen-doi-thuat-toan/changeTypeHash.html).
- **SePay chuyển khoản:** đặt `SEPAY_BANK_CODE`, `SEPAY_BANK_ACCOUNT`, `SEPAY_ACCOUNT_HOLDER`, `SEPAY_WEBHOOK_API_KEY`. `SEPAY_BANK_BIN` có thể đặt thành BIN 6 chữ số; với một số mã ngân hàng phổ biến app tự ánh xạ BIN. Trong cấu hình SePay, đặt mã thanh toán tiền tố `UTE`, hậu tố 12 chữ số; tạo webhook sự kiện tiền vào, xác thực API Key, URL `https://<domain>/api/payment/sepay-webhook`, header `Authorization: Apikey <cùng-khóa>`. Giỏ hàng cho phép chọn sản phẩm; đơn SePay hiển thị VietQR tạo ngay trong app. Đơn chỉ được ghi nhận khi webhook hợp lệ khớp mã lệnh, đúng tài khoản nhận và đủ số tiền. URL công khai HTTPS cần thiết để SePay gọi webhook; Test Mode SePay hỗ trợ giả lập callback. Tài liệu: [SePay Webhooks](https://docs.sepay.vn/tich-hop-webhooks.html), [SePay payment QR](https://docs.sepay.vn/tao-qr-code-vietqr-dong.html), [SePay Test Mode](https://docs.sepay.vn/gia-lap-giao-dich.html).
- **Ví tác giả:** khi IPN thanh toán thành công, phần chia tác giả được ghi một lần vào sổ ví. Tác giả xác thực lại mật khẩu để mở ví và nhập lại mật khẩu khi yêu cầu rút. Số tài khoản được mã hóa AES-GCM bằng `WALLET_ENCRYPTION_KEY_BASE64`. Quản trị viên chuyển khoản qua ngân hàng rồi mới đánh dấu yêu cầu đã chi; từ chối yêu cầu sẽ hoàn số dư. Muốn tự động chuyển khoản cần API chi hộ/payout riêng từ ngân hàng hoặc nhà cung cấp.
- **Mailpit:** chạy SMTP ở `localhost:1025`; giao diện Mailpit thường dùng `localhost:8025`. Có thể đổi `MAIL_HOST` và `MAIL_PORT`.
- **Xác thực email:** đăng ký gửi OTP 6 số dùng một lần, lưu hash OTP và hết hạn sau 10 phút. Tài khoản mới không đăng nhập được cho tới khi xác thực; mỗi mã được nhập tối đa 5 lần và gửi lại có giới hạn tối thiểu một phút. Đăng ký lại bằng email đang chờ xác thực sẽ cập nhật tên/mật khẩu và gửi OTP mới. Cấu hình `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`, `MAIL_FROM` và `APP_PUBLIC_BASE_URL` trong `.env`.
- **Quên mật khẩu:** trang đăng nhập có liên kết yêu cầu email đặt lại. Liên kết ngẫu nhiên chỉ dùng một lần, hết hạn sau 30 phút; chỉ tài khoản đã xác thực mới nhận được email đặt lại.
- **Private storage:** đổi `PRIVATE_STORAGE_DIR` sang thư mục bền vững, được backup và không được expose dưới static web root. ZIP upload giới hạn 50 MB và được kiểm tra trước khi lưu.
- **Dữ liệu dashboard:** `DEMO_SYNTHETIC_SEED=true` tạo bộ dữ liệu demo gắn nhãn `SYNTHETIC` (tài khoản, catalog, đơn hàng, tracking, lead, affiliate và license). Bộ này chỉ thêm một lần; tài khoản synthetic dùng mật khẩu `Synthetic@123`.
- **License key:** có thể cung cấp `LICENSE_PRIVATE_KEY_BASE64`, `LICENSE_PUBLIC_KEY_BASE64` và `LICENSE_ENCRYPTION_KEY_BASE64`; nếu bỏ trống, ứng dụng tự tạo cặp khóa Ed25519 và khóa AES-256 ổn định trong private storage. Sao lưu thư mục này an toàn; mất khóa sẽ làm chữ ký cũ không xác minh được hoặc không giải mã được license đã cấp. Key mới được tạo ngẫu nhiên, chỉ lưu dạng hash và ciphertext AES-GCM; payload ký gắn key với item, sản phẩm và mã đơn.

## Endpoint hữu ích

- `GET /robots.txt` và `GET /sitemap.xml`
- `POST /api/track` nhận tracking event từ trình duyệt
- `POST /api/licenses/verify` xác minh license công khai bằng body JSON `{"licenseKey":"UTE-..."}`; giới hạn 30 lần/phút/IP
- `GET /api/licenses/public-key` trả public key Ed25519 và `keyId` để phần mềm bên ngoài xác minh chữ ký
- `GET /api/payment/vnpay-ipn` callback IPN của VNPay (POST cũng được hỗ trợ)
- `/author/wallet` ví thu nhập và lịch sử rút của tác giả
- `/admin/withdrawals` xử lý yêu cầu rút tiền
- WebSocket/STOMP: `/ws`, notification queue `/user/queue/notifications`

## Ghi chú

Ứng dụng dùng PostgreSQL hiện có trong repo và Spring Security. Email, VNPay và thông báo WebSocket cần dịch vụ tương ứng đang chạy để kiểm tra tích hợp ngoài demo. License kiểm tra trạng thái thanh toán/thu hồi ở database; việc kích hoạt thiết bị hiện là quy trình thủ công trong trang tài khoản, chưa phải SDK nhúng để khóa/mở chức năng bên trong ứng dụng do người bán phát hành. Thông tin đăng nhập demo chỉ dành cho local; hãy thay hoặc tắt dữ liệu demo khi triển khai môi trường dùng thật.
