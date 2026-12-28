# Kiểm chứng các tuyến thanh toán

Cập nhật 28/12/2026. Nguồn khai báo duy nhất trong code là [`backend/util/paymentMethods.js`](../backend/util/paymentMethods.js); app hỏi `GET /api/order/payment-methods` rồi mới vẽ màn Thanh toán.

## FoodGo có ba tuyến, không phải bốn

| Tuyến | Trạng thái | Đã chứng minh được | Chưa chứng minh |
|---|---|---|---|
| **COD** | Chạy được | Chạy trên server local qua HTTP: đặt → xác nhận → giao → đã giao, 130.000đ, cộng 13 điểm, có thông báo | Chưa có đơn COD nào giao xong trên server thật |
| **VNPay** | Chạy được trên sandbox, đã bật trên server thật từ 28/12/2026 12:25 | Hai giao dịch sandbox thật 40.000đ trả bằng thẻ thử, một ở máy phát triển và một trên server thật; ở server thật, IPN do VNPay tự gọi về đã ghi đơn "đã trả" (xem bên dưới) | Trả tiền từ app trên điện thoại; tiền thật (cần hợp đồng merchant với VNPay) |
| **ZaloPay** | Tắt (thiếu khóa) | Tạo MAC, xử lý callback (test tự động, cổng được giả lập) | **Chưa có giao dịch nào được trả tiền.** Đã tạo đơn thật trên sandbox bằng merchant mẫu công khai của ZaloPay, chưa có khóa riêng |

"Quét QR" không phải tuyến thứ tư: màn QR chỉ hiển thị link VNPay hoặc ZaloPay dưới dạng mã.

## Kết quả `npm run check:payments`

Chạy ngày 28/12/2026 lúc 10:53 (giờ Việt Nam) trên database của server thật, chỉ đọc:

| Tuyến | Đủ khóa | Gọi thử cổng | Số đơn | Đã trả | Đã giao |
|---|---|---|---|---|---|
| cod | có | không cần cổng | 4 | 0 | 0 |
| vnpay | có | từ chối, mã lỗi 71 | 7 | 1 | 0 |
| zalopay | không | chưa gọi | 0 | 0 | 0 |

Đơn VNPay duy nhất ghi "đã trả" (mã giao dịch 99000123, 24/10/2026) là **IPN giả lập lúc phát triển**: giờ trả tiền sớm hơn giờ tạo đơn 33 giây. Không dùng đơn này làm minh chứng.

## Thử trên cổng sandbox thật, 28/12/2026 lúc 11:09

Mở bằng Chrome tự động trên máy phát triển, không qua server thật:

| Cổng | Đã làm | Kết quả |
|---|---|---|
| VNPay | Mở link thanh toán do FoodGo tạo | Trang báo "Website này chưa được phê duyệt", mã tra cứu jUDXMGowJm |
| ZaloPay | Tạo đơn 50.000đ bằng `util/zalopay.js`, merchant mẫu 15847 trong kho mã chính thức `zalopay-samples` | Cổng nhận, mã đơn 261228_bc5197e02fefc64f |
| ZaloPay | Truy vấn đơn vừa tạo | Trả mã 3, "Giao dịch chưa được thực hiện", đúng vì chưa trả tiền |
| ZaloPay | Mở trang trả tiền | Trang báo "Dịch vụ thanh toán đang được bảo trì" với cả hai merchant mẫu 15847 và 2554 |

## Giao dịch VNPay sandbox đầu tiên, 28/12/2026 lúc 11:38

Chạy trên máy phát triển, database local, đặt hàng qua HTTP rồi trả tiền trên trang VNPay bằng trình duyệt tự động. Khóa sandbox mới (mã website 12B9F0RG), thẻ thử NCB do VNPay cấp trong email.

| Mục | Giá trị |
|---|---|
| Mã đơn | 5bdf1bd6-c631-4b15-bc66-cfd6f8c8639b |
| Mã giao dịch VNPay | 15782775 |
| Số tiền | 40.000đ |
| Mã kết quả / trạng thái | 00 / 00 |
| Nguồn ghi nhận | Return URL, chữ ký hợp lệ |
| Sau khi trả | Có dòng trong bảng `payments`, khách nhận thông báo "Đặt hàng & thanh toán thành công" |

Ảnh: [nhập OTP](minh-chung-vnpay/1-nhap-otp.png), [kết quả](minh-chung-vnpay/2-thanh-cong.png). Đây là tiền thử, không phải doanh thu.

## Giao dịch VNPay trên server thật, 28/12/2026 lúc 12:26

Đặt hàng qua API `https://3-25-35-122.sslip.io` bằng tài khoản thử, trả bằng thẻ thử NCB qua trình duyệt tự động.

| Mục | Giá trị |
|---|---|
| Mã đơn | 8d6e2693-e456-4100-a5db-b147f9be1231 |
| Mã giao dịch VNPay | 15782848 |
| Số tiền | 40.000đ |
| Nguồn ghi nhận | **IPN do VNPay gọi về**, Return URL đến sau và không ghi trùng |
| Sau khi trả | Đơn "đã trả", đã xác nhận; khách nhận thông báo "Đặt hàng & thanh toán thành công" |

Ảnh: [nhập OTP](minh-chung-vnpay/3-server-that-nhap-otp.png), [kết quả](minh-chung-vnpay/4-server-that-thanh-cong.png). Đây là tiền thử, không phải doanh thu.

## Khách không còn gặp cổng hỏng

Có từ bản app 1.0.1 và backend đi kèm:

- Cổng thiếu khóa, hoặc không có trong `PAYMENT_METHODS`, sẽ không hiện trong app.
- Gửi thẳng lên API một cổng chưa sẵn sàng: `400`, không tạo đơn, không trừ kho.
- Phương thức lạ (ví dụ `momo`): `400`. Trước đây server âm thầm đổi thành COD.
- Cổng sandbox hiện kèm dòng "Môi trường thử nghiệm, không trừ tiền thật".

## Cách hoàn tất VNPay và ZaloPay

1. VNPay: server thật đã dùng khóa sandbox mới và nhận được IPN. Còn lại: trả thử một đơn từ app. ZaloPay: xin khóa sandbox từ bộ phận kinh doanh, đặt callback `https://3-25-35-122.sslip.io/api/order/zalopay/callback`, rồi điền `ZALOPAY_APP_ID`, `ZALOPAY_KEY1`, `ZALOPAY_KEY2`.
2. Chạy `npm run check:payments` tới khi cột "Gọi thử cổng" báo OK.
3. Bật cổng: `PAYMENT_METHODS=cod,vnpay` (thêm `zalopay` nếu có), khởi động lại server.
4. Trả một đơn bằng thẻ thử của cổng, rồi điền bảng dưới. Chỉ khi đó mới được ghi là "đã chạy thật trên sandbox".

| Tuyến | Ngày giờ | Mã đơn | Mã giao dịch của cổng | Ảnh màn hình |
|---|---|---|---|---|
| VNPay (máy phát triển) | 28/12/2026 11:38 | 5bdf1bd6-c631-4b15-bc66-cfd6f8c8639b | 15782775 | [ảnh](minh-chung-vnpay/2-thanh-cong.png) |
| VNPay (server thật) | 28/12/2026 12:26 | 8d6e2693-e456-4100-a5db-b147f9be1231 | 15782848 | [ảnh](minh-chung-vnpay/4-server-that-thanh-cong.png) |
| ZaloPay | | | | |
