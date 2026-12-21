# Giai đoạn 4 — Học phí: phiếu thu, thanh toán, công nợ

> Đọc `00-context.md` trước. Cần xong giai đoạn 1–3 (ghi danh và điểm danh quyết định số buổi tính phí). Chỉ Admin thao tác; giáo viên không thấy học phí.

## Mục tiêu

Admin thiết lập mức phí theo lớp, hệ thống lập phiếu thu mỗi tháng gộp mọi lớp của một học sinh, Admin ghi nhận thanh toán và theo dõi công nợ; gia đình xem phiếu thu.

## Thực thể

- **FeePlan**: `id`, `class_id`, `type` (`MONTHLY` | `PER_SESSION` | `COURSE`), `unit_price`, `effective_from`.
- **Invoice**: `id`, `student_id`, `period` (tháng), `total`, `discount`, `previous_debt`, `amount_due`, `due_date`, `status` (`DRAFT` | `ISSUED` | `PARTIAL` | `PAID` | `OVERDUE` | `VOID`).
- **InvoiceLine**: `id`, `invoice_id`, `enrollment_id`, `description`, `billable_sessions`, `unit_price`, `amount`.
- **Payment**: `id`, `invoice_id`, `amount`, `method` (`CASH` | `TRANSFER`), `paid_at`, `received_by`, `note`. Một phiếu có thể đóng nhiều lần.

(`Enrollment.discount_percent` đã có từ giai đoạn 2.)

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| AD-10 | Mức phí | Thiết lập `FeePlan` theo lớp, hiệu lực từ ngày; 3 hình thức: theo tháng, theo buổi, theo khóa |
| AD-10 | Giảm giá | Giảm theo ghi danh: anh chị em, học bổng, đóng trước |
| AD-10 | Lập phiếu thu | Tác vụ định kỳ (vd. ngày 1 hàng tháng) tạo phiếu `DRAFT` cho mỗi học sinh, gộp mọi lớp đang học; Admin kiểm tra, điều chỉnh rồi phát hành → `ISSUED` + thông báo cho gia đình |
| AD-10 | Ghi nhận thanh toán | Tiền mặt / chuyển khoản; đóng nhiều lần; in biên lai |
| AD-10 | Công nợ | Danh sách học sinh còn nợ, lọc theo tháng, theo lớp; tổng nợ |
| AD-10 | Nhắc nợ | Quá hạn thì gửi nhắc cho gia đình (trong web); Admin gửi nhắc hàng loạt cho danh sách còn nợ |
| AD-12 | Báo cáo | Doanh thu theo tháng / lớp; công nợ |
| PH-08 | Gia đình xem | Phiếu thu theo kỳ (chi tiết số buổi, giảm giá), trạng thái đã đóng / còn nợ, lịch sử thanh toán, thông tin chuyển khoản |

## Quy tắc áp dụng

- **BR-10** Buổi do trung tâm hủy mà không dạy bù cho cả lớp → **không tính phí**; buổi học sinh vắng vẫn tính phí.
- **BR-11** Vào lớp giữa kỳ (hình thức theo tháng) → tính theo tỉ lệ số buổi còn lại trong tháng; học thử (`TRIAL`) không tính phí.
- **BR-12** Bảo lưu thì ngừng sinh phiếu thu; nghỉ hẳn thì chốt công nợ đến ngày nghỉ.
- **BR-13** Phiếu đã có thanh toán **không được xóa**; chỉ điều chỉnh bằng dòng giảm / hoàn tiền có lý do và ghi nhật ký. Dùng `VOID` thay cho xóa.
- Một phiếu / học sinh / kỳ; gộp các lớp của học sinh đó vào `InvoiceLine`.
- Tiền tệ VNĐ, làm tròn đến 1.000 đ. Dùng số nguyên (đồng), không dùng số thực.
- Mọi thao tác về tiền ghi `AuditLog` (ai thu, lúc nào).

## Công thức

```
Phải thu(kỳ) = Σ_lớp ( số buổi tính phí × đơn giá ) − giảm giá + nợ kỳ trước
```

Hình thức theo tháng: dùng mức cố định mỗi tháng (áp dụng BR-10, BR-11). Hình thức theo khóa: thu trọn gói khi ghi danh, có thể chia nhiều đợt.

## Màn hình

Admin: Mức phí theo lớp; Lập & phát hành phiếu thu; Thu tiền; Công nợ; Doanh thu. Gia đình: Học phí (phiếu thu, lịch sử đóng).

## Tiêu chí nghiệm thu

- [ ] Học sinh học 2 lớp có đúng 1 phiếu / tháng gồm 2 dòng.
- [ ] Buổi trung tâm hủy không bù không tính vào phiếu; buổi học sinh vắng vẫn tính.
- [ ] Vào lớp giữa tháng (theo tháng) tính theo tỉ lệ buổi còn lại; học thử không tính.
- [ ] Đóng một phần chuyển trạng thái `PARTIAL`; phần còn lại thành nợ kỳ sau.
- [ ] Không xóa được phiếu đã có thanh toán; điều chỉnh để lại dấu vết.
- [ ] Giáo viên gọi API học phí nhận 403; gia đình chỉ thấy phiếu của học sinh gắn với mình.
- [ ] Có test cho công thức (giảm giá, tỉ lệ, nợ kỳ trước) bằng số nguyên.

## Ngoài phạm vi

Cổng thanh toán trực tuyến, QR động, tính lương giáo viên đầy đủ (chỉ có báo cáo số buổi dạy ở giai đoạn 3), xuất hóa đơn điện tử.
