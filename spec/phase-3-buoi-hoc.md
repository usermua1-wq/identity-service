# Giai đoạn 3 — Buổi học, điểm danh, báo nghỉ, học bù

> Đọc `00-context.md` trước. Cần xong giai đoạn 1–2 (có lớp, lịch cố định và ghi danh).

## Mục tiêu

Hệ thống sinh buổi học từ lịch cố định; giáo viên điểm danh trên điện thoại; gia đình báo nghỉ; Admin xếp học bù; vắng không báo thì cảnh báo ngay.

## Thực thể

- **Session**: `id`, `class_id`, `date`, `start_time`, `end_time`, `room_id`, `teacher_id` (người thực dạy), `type` (`REGULAR` | `MAKEUP`), `status` (`SCHEDULED` | `DONE` | `CANCELLED`), `content` (nội dung đã dạy).
- **Attendance**: `id`, `session_id`, `student_id`, `status` (`PRESENT` | `ABSENT_NOTIFIED` | `ABSENT_UNNOTIFIED` | `LATE`), `note`, `marked_by`, `marked_at`. Mỗi học sinh mỗi buổi **một** dòng.
- **AbsenceNotice**: `id`, `student_id`, `session_id`, `reason`, `created_by` (user), `created_at`, `makeup_session_id` (nullable), `status` (`ACTIVE` | `CANCELLED`).

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| AD-06 | Sinh buổi học | Tác vụ định kỳ sinh `Session` từ `ClassSchedule` cho khoảng tới trước (vd. 4 tuần); Admin hủy / dời buổi (nghỉ lễ, giáo viên bận), đổi giáo viên dạy thay, thêm buổi bù cho cả lớp |
| GV-01/02 | Giáo viên xem lịch | Buổi dạy hôm nay và tuần này; thấy buổi bị hủy / dời; buổi dạy thay và buổi bù |
| GV-04 | Điểm danh | Theo buổi, trên điện thoại: Có mặt / Vắng có báo / Vắng không báo / Đi muộn; học sinh đã báo nghỉ được **điền sẵn** `ABSENT_NOTIFIED`; sửa được trong 24 giờ, sau đó chỉ Admin |
| GV-05 | Nhật ký buổi học | Ghi nội dung đã dạy khi đóng buổi (chuyển `DONE`) |
| PH-04 | Gia đình xem lịch | Lịch gộp mọi lớp của con theo tuần; thấy buổi bị hủy / dời và buổi học bù |
| PH-05 | Chuyên cần | Lịch sử điểm danh từng buổi; tổng có mặt / vắng / muộn theo tháng |
| PH-06 | Báo nghỉ | Báo nghỉ một hoặc nhiều buổi **trước giờ học** (kèm lý do); hủy báo nghỉ trước buổi học; xem buổi học bù đã xếp |
| AD-09 | Học bù | Xem báo nghỉ; xếp học sinh vào buổi cùng nội dung ở lớp khác hoặc buổi bù riêng; gia đình nhận lịch |
| PH-11 | Cảnh báo | Vắng không báo → gửi cảnh báo ngay cho mọi tài khoản gia đình gắn với học sinh đó |
| AD-12 | Báo cáo | Tỉ lệ chuyên cần theo lớp / học sinh; số buổi thực dạy của từng giáo viên theo tháng (căn cứ tính lương) |

## Quy tắc áp dụng

- **BR-05** Chỉ giáo viên được xếp dạy buổi đó (hoặc giáo viên dạy thay) mới điểm danh; sửa trong 24 giờ, sau đó chỉ Admin.
- **BR-06** Báo nghỉ phải gửi **trước giờ bắt đầu** buổi học; báo nghỉ được điền sẵn "Vắng có báo" khi điểm danh.
- **BR-07** Chỉ vắng có báo mới được xếp học bù; tối đa **2 buổi bù mỗi tháng mỗi lớp** (cấu hình); buổi bù phải còn chỗ trong phòng.
- **BR-08** Vắng không báo → cảnh báo gia đình ngay sau khi điểm danh.
- BR-04 lịch / phòng / giáo viên không chồng giờ cũng áp dụng cho buổi dời, buổi bù và buổi dạy thay.
- Học sinh `ON_HOLD` hoặc `LEFT` không xuất hiện trong danh sách điểm danh các buổi sau ngày đó.
- Khi Admin đổi giáo viên dạy thay: quyền điểm danh và số buổi dạy chuyển sang giáo viên dạy thay.
- Mọi thay đổi điểm danh ghi `AuditLog`.

## Luồng báo nghỉ và học bù (tóm tắt)

1. Gia đình báo nghỉ trước giờ học → hệ thống lưu `AbsenceNotice`.
2. Giáo viên điểm danh: học sinh đã báo nghỉ được điền sẵn "Vắng có báo". Học sinh vắng mà không có báo nghỉ → ghi "Vắng không báo" và gửi cảnh báo cho gia đình.
3. Với "Vắng có báo": Admin xếp học bù (nếu còn trong hạn mức BR-07) → gia đình nhận lịch học bù.
4. Cuối buổi: giáo viên ghi nội dung đã dạy và đóng buổi.

## Màn hình

Admin: Lịch tổng; Chi tiết buổi; Báo nghỉ & học bù. Giáo viên: Lịch dạy; Chi tiết buổi (điểm danh, nội dung buổi). Gia đình: Lịch học; Chuyên cần; Báo nghỉ.

## Tiêu chí nghiệm thu

- [ ] Chạy tác vụ sinh buổi cho lớp T2–T4–T6 tạo đúng buổi cho khoảng đã chọn, không tạo trùng khi chạy lại.
- [ ] Báo nghỉ sau giờ bắt đầu bị từ chối; báo nghỉ hợp lệ được điền sẵn khi điểm danh.
- [ ] Điểm danh lớp 20 học sinh trên điện thoại thao tác được trong dưới 1 phút.
- [ ] Giáo viên không điểm danh được buổi của giáo viên khác; sau 24 giờ không sửa được, chỉ Admin sửa.
- [ ] Vắng không báo tạo cảnh báo cho tất cả tài khoản gia đình gắn với học sinh.
- [ ] Xếp bù quá 2 buổi/tháng/lớp hoặc vào buổi hết chỗ bị từ chối.
- [ ] Báo cáo số buổi dạy của giáo viên khớp với số buổi `DONE`.

## Ngoài phạm vi

Điểm danh bằng QR / vân tay; Zalo / SMS (chỉ cảnh báo trong web).
