# Giai đoạn 6 — Hoàn thiện: thông báo, tin nhắn, cảnh báo, báo cáo, xuất dữ liệu

> Đọc `00-context.md` trước. Cần xong giai đoạn 1–4 (giai đoạn 5 tùy chọn).

## Mục tiêu

Hoàn thiện giao tiếp giữa trung tâm, giáo viên và gia đình; gom các cảnh báo rời rạc đã có thành một hệ thống; Admin có báo cáo và xuất Excel.

## Thực thể

- **Announcement**: `id`, `title`, `content`, `attachment`, `scope` (`ALL` | `CLASS` | `SUBJECT` | `DEBTORS`), `scope_ref`, `require_ack` (bool), `scheduled_at`, `sender_id`.
- **AnnouncementRead**: `announcement_id`, `user_id`, `read_at`.
- **Conversation / Message**: `conversation_id`, `sender_id`, `content`, `created_at`, `read_at`. Mỗi cuộc trò chuyện giữa 1 tài khoản gia đình và 1 giáo viên (hoặc Admin).
- **Notification** (trung tâm thông báo): `id`, `user_id`, `type`, `payload`, `read_at`, `created_at`.

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| AD-11 | Thông báo (Admin) | Gửi toàn trung tâm, theo lớp, theo môn hoặc theo danh sách còn nợ; hẹn giờ; xem tỉ lệ đã đọc |
| GV-09 | Thông báo lớp (GV) | Gửi cho các gia đình trong lớp mình dạy |
| PH-09 | Nhận thông báo | Chuông thông báo trong web; bấm "Đã đọc" / xác nhận với thông báo yêu cầu xác nhận |
| GV-10 / PH-10 | Tin nhắn | Giáo viên ↔ gia đình lớp mình; gia đình ↔ Admin; chưa đọc / đã đọc |
| PH-11 | Cảnh báo tự động (gom lại) | Vắng không báo; điểm dưới ngưỡng; bài tập quá hạn; học phí sắp / đã quá hạn → đều đi qua `Notification` |
| AD-12 | Báo cáo | Sĩ số và chỗ trống từng lớp; học sinh mới / nghỉ theo tháng; tỉ lệ chuyên cần; doanh thu, công nợ; số buổi dạy của từng giáo viên; **xuất Excel** |
| AD-13 | Hệ thống | Sao lưu dữ liệu; cấu hình tham số (hạn báo nghỉ, số buổi bù tối đa, ngày lập phiếu thu, thời hạn sửa điểm danh) |
| — | Import Excel | Nhập hàng loạt học sinh / giáo viên từ file mẫu (nếu chưa làm ở giai đoạn 2) |

## Quy tắc áp dụng

- **BR-15** Gia đình chỉ nhắn tin với giáo viên đang dạy một lớp của con mình; Admin nhắn với mọi gia đình.
- Giáo viên chỉ gửi thông báo cho lớp mình dạy; không gửi theo danh sách còn nợ.
- Kênh thông báo: trong web là **bắt buộc**; email là tùy chọn; Zalo / SMS để giai đoạn sau.
- Học sinh nghỉ hẳn (`LEFT`) không nhận thông báo theo lớp mới; nhận được thông báo công nợ còn lại.
- Báo cáo xuất Excel chỉ Admin được dùng; giáo viên chỉ xem thống kê của lớp mình.

## Màn hình

Admin: Gửi thông báo; Báo cáo (có nút xuất Excel); Cấu hình; Sao lưu. Giáo viên: Thông báo lớp; Tin nhắn. Gia đình: Trung tâm thông báo; Tin nhắn.

## Tiêu chí nghiệm thu

- [ ] Thông báo theo lớp chỉ đến đúng các gia đình có học sinh trong lớp; thông báo "còn nợ" chỉ đến các gia đình còn nợ.
- [ ] Thông báo hẹn giờ được gửi đúng giờ và thống kê đã đọc chính xác.
- [ ] Gia đình không nhắn được cho giáo viên không dạy con mình.
- [ ] Mọi loại cảnh báo (vắng không báo, điểm thấp, bài quá hạn, học phí) đều xuất hiện trong trung tâm thông báo.
- [ ] Báo cáo doanh thu và công nợ khớp số liệu giai đoạn 4; xuất Excel mở được.
- [ ] Đổi tham số cấu hình có hiệu lực mà không cần sửa mã.

## Ngoài phạm vi

Gọi video, chat nhóm, đẩy thông báo ra điện thoại (push), nhiều chi nhánh, tuyển sinh / quản lý khách hàng tiềm năng.
