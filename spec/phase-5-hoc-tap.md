# Giai đoạn 5 — Học tập: nhận xét, bài tập, bài kiểm tra

> Đọc `00-context.md` trước. Cần xong giai đoạn 1–3 (lớp, buổi học, ghi danh). Không phụ thuộc giai đoạn 4.

## Mục tiêu

Giáo viên nhận xét học sinh, giao bài tập, nhập điểm bài kiểm tra; gia đình thấy tiến bộ của con. Không có xếp loại hay điểm trung bình theo thông tư.

## Thực thể

- **Comment**: `id`, `session_id` (nullable), `student_id`, `teacher_id`, `type` (`SESSION` | `MONTHLY`), `period` (cho nhận xét tháng), `content`, `created_at`.
- **Homework**: `id`, `class_id`, `session_id` (nullable), `title`, `description`, `attachment`, `due_date`, `teacher_id`.
- **HomeworkResult**: `homework_id`, `student_id`, `status` (`NOT_DONE` | `DONE` | `LATE`), `score` (nullable), `comment`.
- **Test**: `id`, `class_id`, `name`, `date`, `max_score` (mặc định 10), `published` (bool), `teacher_id`.
- **TestScore**: `test_id`, `student_id`, `score`.

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| GV-06 | Nhận xét | Nhận xét nhanh từng học sinh sau buổi (mẫu có sẵn + ghi thêm); nhận xét định kỳ hàng tháng |
| GV-07 | Bài tập về nhà | Giao bài kèm tệp và hạn nộp; đánh dấu đã làm / chưa làm; chấm điểm hoặc nhận xét |
| GV-08 | Bài kiểm tra | Tạo bài kiểm tra (tên, ngày, thang điểm); nhập điểm cả lớp; lưu nháp; **công bố** để gia đình xem |
| GV-11 | Thống kê cá nhân | Tiến bộ điểm từng học sinh; học sinh vắng nhiều; số buổi mình đã dạy trong tháng |
| PH-07 | Kết quả học tập (gia đình) | Nhật ký buổi học, nhận xét của giáo viên, bài tập và trạng thái, điểm kiểm tra đã công bố, biểu đồ tiến bộ điểm theo lớp |
| PH-11 | Cảnh báo | Điểm kiểm tra dưới ngưỡng; bài tập quá hạn chưa làm |
| AD | Giám sát | Admin xem nhận xét, bài tập, điểm (chỉ xem) |

## Quy tắc áp dụng

- **BR-09** Gia đình chỉ thấy điểm **đã công bố** và chỉ thấy điểm của con mình, không thấy điểm bạn khác. Điểm nháp chỉ giáo viên thấy.
- Giáo viên chỉ tạo / sửa dữ liệu cho lớp mình dạy; buổi dạy thay thì giáo viên dạy thay được ghi nhận xét cho buổi đó.
- Điểm: số trong khoảng `0..max_score`; hiển thị 1 chữ số thập phân.
- Sửa điểm đã công bố ghi `AuditLog` và thông báo cho gia đình.
- Học sinh đã nghỉ lớp (`LEFT`) vẫn xem được lịch sử nhận xét, điểm cũ.

## Màn hình

Giáo viên: Nhận xét (trong chi tiết buổi); Bài tập; Bài kiểm tra; Thống kê lớp. Gia đình: Kết quả học tập; Bài tập. Admin: màn hình xem.

## Tiêu chí nghiệm thu

- [ ] Điểm nháp chưa công bố không xuất hiện ở tài khoản gia đình; sau công bố thì có.
- [ ] Gia đình học sinh A không đọc được điểm / nhận xét của học sinh B (API).
- [ ] Giáo viên không tạo bài tập / bài kiểm tra cho lớp mình không dạy.
- [ ] Sửa điểm đã công bố tạo dòng `AuditLog` và thông báo cho gia đình.
- [ ] Biểu đồ tiến bộ điểm hiển thị đúng theo thứ tự thời gian.

## Ngoài phạm vi

Làm bài và chấm trắc nghiệm trực tuyến, nộp bài qua web (chỉ đánh dấu trạng thái), xếp hạng giữa học sinh, học bạ.
