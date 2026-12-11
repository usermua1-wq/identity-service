# Giai đoạn 2 — Danh mục, giáo viên, học sinh, lớp học, ghi danh

> Đọc `00-context.md` trước. Cần xong giai đoạn 1.

## Mục tiêu

Admin dựng được dữ liệu nền: môn, phòng, giáo viên, học sinh, lớp có lịch cố định, và ghi danh học sinh vào lớp. Giáo viên và gia đình xem được phần của mình.

## Thực thể

- **Subject**: `id`, `name`. **Level** (cấp độ): `id`, `name` (VD: Lớp 9, Luyện thi vào 10). **Room**: `id`, `name`, `capacity`.
- **Teacher**: `id`, `user_id`, `full_name`, `phone`, `email`, `subjects` (môn dạy được), `type` (`FULL_TIME` | `PART_TIME`), `status`.
- **Student**: `id`, `code` (mã HS), `full_name`, `dob`, `school`, `school_grade`, `parent_name`, `parent_phone`, `note`, `status` (`ACTIVE` | `INACTIVE`).
- **AccountStudent**: `user_id`, `student_id` (một tài khoản `FAMILY` gắn 1..n học sinh).
- **Class**: `id`, `name` (VD: Toán 9 – Ca tối A), `subject_id`, `level_id`, `teacher_id`, `room_id`, `start_date`, `end_date`, `max_students`, `status` (`UPCOMING` | `ACTIVE` | `CLOSED`).
- **ClassSchedule**: `class_id`, `weekday` (2..8), `start_time`, `end_time` (lịch cố định, dùng ở giai đoạn 3 để sinh buổi học).
- **Enrollment**: `id`, `student_id`, `class_id`, `joined_at`, `left_at`, `status` (`TRIAL` | `ACTIVE` | `ON_HOLD` | `LEFT`), `discount_percent` (hoặc số tiền giảm; giai đoạn 4 dùng).

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| AD-02 | Gắn học sinh vào tài khoản gia đình | Gắn 1..n học sinh; tìm tài khoản có sẵn theo SĐT phụ huynh để tránh tạo trùng |
| AD-03 | Danh mục | CRUD môn, cấp độ, phòng + sức chứa |
| AD-04 | Giáo viên | CRUD hồ sơ, môn dạy được, hình thức; ngừng cộng tác thì khóa tài khoản và giữ dữ liệu |
| AD-05 | Mở lớp | Tạo lớp với môn, cấp độ, giáo viên, phòng, lịch cố định, ngày bắt đầu / kết thúc, sĩ số tối đa; đóng lớp |
| AD-07 | Hồ sơ học sinh | CRUD; tìm kiếm theo tên / mã / SĐT |
| AD-08 | Ghi danh | Ghi danh vào lớp; chuyển lớp; bảo lưu; cho nghỉ học; học thử |
| GV-02/03 | Giáo viên xem | Danh sách lớp của mình, học sinh đang học trong từng lớp (không có học phí) |
| PH-01/03 | Gia đình xem | Chọn học sinh (nếu nhiều con); danh sách lớp đang học, môn, giáo viên, phòng, ngày bắt đầu / kết thúc |

## Quy tắc áp dụng

- **BR-03** Không ghi danh khi lớp đã đủ sĩ số tối đa, hoặc **trùng giờ** với lớp khác học sinh đang học.
- **BR-04** Lịch lớp không được chồng giờ: một giáo viên hoặc một phòng không có hai lớp trùng giờ trong cùng ngày thuộc khoảng thời gian lớp mở.
- BR-14 không xóa cứng học sinh, giáo viên, lớp đã có dữ liệu; chỉ đổi trạng thái.
- Chuyển lớp = đóng ghi danh cũ (`left_at`) + tạo ghi danh mới; giữ lịch sử.
- Lọc phạm vi dữ liệu: giáo viên chỉ thấy lớp có `teacher_id` là mình; gia đình chỉ thấy học sinh trong `AccountStudent` của tài khoản.

## Màn hình

Admin: Danh mục; Giáo viên; Học sinh (danh sách, chi tiết, ghi danh); Lớp học (danh sách, tạo / sửa, danh sách học sinh trong lớp); Lịch tổng (theo phòng / giáo viên). Giáo viên: Lớp của tôi, Danh sách học sinh lớp. Gia đình: Chọn học sinh, Lớp đang học.

## Tiêu chí nghiệm thu

- [ ] Tạo lớp có lịch T2–T4–T6 18:00–19:30; tạo lớp thứ hai trùng phòng hoặc giáo viên cùng giờ bị từ chối.
- [ ] Ghi danh học sinh vào lớp đủ sĩ số hoặc trùng giờ bị từ chối với thông báo rõ ràng.
- [ ] Chuyển lớp giữ nguyên lịch sử ghi danh cũ.
- [ ] Giáo viên A không đọc được lớp / học sinh của giáo viên B (API trả 403 hoặc rỗng).
- [ ] Tài khoản gia đình gắn 2 học sinh thấy cả hai; không thấy học sinh khác.
- [ ] Mọi thay đổi ghi `AuditLog`.

## Ngoài phạm vi

Điểm danh và buổi học (giai đoạn 3); học phí (giai đoạn 4); import Excel (có thể làm cuối giai đoạn nếu còn thời gian).
