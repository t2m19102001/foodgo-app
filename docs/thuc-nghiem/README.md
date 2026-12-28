# Thực nghiệm người dùng FoodGo

> **Trạng thái: CHƯA CÓ SỐ LIỆU.** Bộ này là công cụ để tiến hành thử nghiệm với người thật. Hai file CSV chỉ có dòng tiêu đề.
> Khi chưa chạy với người thật, báo cáo phải ghi "chưa thực hiện", không điền số minh họa.

## Mục tiêu

1. Người lần đầu dùng app có tự đặt được món không, mất bao lâu, vướng ở đâu.
2. Mức dễ dùng cảm nhận được, đo bằng thang SUS (0-100).

## Người tham gia

- 5-8 người, từ 18 tuổi, từng đặt đồ ăn qua điện thoại, **không thuộc nhóm làm đồ án**.
- Ghi mã P1, P2..., không ghi tên. Mẫu nhỏ nên kết quả chỉ để tìm lỗi giao diện, không suy ra cho mọi người dùng.

## Chuẩn bị

- APK release cài trên điện thoại Android thật, có mạng.
- Mỗi người một tài khoản thử, địa chỉ và số điện thoại giả. Ghi lại phiên bản app và ngày thử.
- Trợ lý AI dùng gói Groq miễn phí, giới hạn 100 lượt gọi/ngày cho cả hệ thống; mỗi câu hỏi tốn 1-3 lượt. Không chạy `npm run ai:eval` trong ngày thử.
- Báo trước cho người quản trị để xác nhận các đơn thử.

## Cách tiến hành (khoảng 25 phút mỗi người)

1. Đọc [phiếu đồng ý](phieu-dong-y.md), người tham gia đồng ý thì mới bắt đầu.
2. Giao từng nhiệm vụ bên dưới, đọc nguyên văn, không chỉ cách làm. Bấm giờ từ lúc đọc xong.
3. Ghi vào `ket-qua-nhiem-vu.csv`: `hoan_thanh` = 1 nếu tự làm được, 0 nếu bỏ cuộc, quá 5 phút hoặc phải nhắc.
4. Phát [bảng hỏi SUS](bang-hoi-sus.md), ghi vào `ket-qua-sus.csv`.
5. Hỏi thêm: "Chỗ nào làm bạn khó chịu nhất?" và "Bạn mong đợi gì mà app không có?"

| Mã | Nhiệm vụ đọc cho người tham gia | Hoàn thành khi |
|---|---|---|
| T1 | Tạo tài khoản và đăng nhập | Thấy Trang chủ |
| T2 | Tìm một món dưới 50.000đ mà bạn muốn ăn | Mở đúng trang chi tiết món |
| T3 | Đặt hai món khác nhau, trả tiền mặt khi nhận | Đơn hiện trong mục Đơn hàng |
| T4 | Xem đơn vừa đặt đang ở bước nào | Nói đúng trạng thái đơn |
| T5 | Hỏi trợ lý AI giá của một món bất kỳ | Nhận câu trả lời, nói được giá |
| T6 | Đổi ý, hủy đơn vừa đặt | Đơn chuyển sang Đã hủy |

## Tính kết quả

```bash
node docs/thuc-nghiem/tinh-diem.mjs
```

Script báo lỗi nếu chưa có dữ liệu, thiếu câu trả lời hoặc điểm ngoài 1-5. Trong báo cáo, nêu số người, ngày thử, phiên bản app, bảng kết quả, và danh sách vấn đề kèm số người gặp.
Giữ hai file CSV gốc làm minh chứng.
