# 00 — Bối cảnh chung (đọc trước mọi giai đoạn)

Web quản lý học sinh cho **một trung tâm học thêm** (một cơ sở). Mọi giai đoạn đều dựa trên file này.

## Vai trò (chỉ 3, không có vai trò con)

| Vai trò | Mã | Ai dùng | Phạm vi dữ liệu |
| --- | --- | --- | --- |
| Admin | `ADMIN` | Chủ trung tâm, giáo vụ, thu ngân | Toàn trung tâm |
| Giáo viên | `TEACHER` | Chỉ giáo viên bộ môn (không có chủ nhiệm) | Các lớp được phân công + học sinh trong các lớp đó |
| Phụ huynh / Học sinh | `FAMILY` | Phụ huynh và học sinh, **quyền như nhau** | Các học sinh gắn với tài khoản |

- Một tài khoản `FAMILY` gắn với 1..n học sinh (bảng `AccountStudent`). Phụ huynh có nhiều con chỉ cần một tài khoản. Admin có thể cấp thêm tài khoản `FAMILY` cho học sinh, cùng quyền.
- Giáo viên **không thấy học phí** và **không ghi danh** học sinh.

## Kiểm soát quyền 2 lớp (bắt buộc ở server)

1. Theo vai trò: được gọi API / dùng chức năng nào.
2. Theo phạm vi dữ liệu: giáo viên chỉ thấy lớp mình được phân công; `FAMILY` chỉ thấy học sinh gắn với tài khoản mình.

Không dựa vào việc ẩn nút ở giao diện. Mỗi endpoint phải kiểm tra cả hai lớp.

## Ma trận phân quyền

| Chức năng | Admin | Giáo viên | Phụ huynh / Học sinh |
| --- | --- | --- | --- |
| Tài khoản | Tạo, sửa, khóa, đặt lại mật khẩu, gắn học sinh | Sửa hồ sơ cá nhân, đổi mật khẩu | Sửa hồ sơ cá nhân, đổi mật khẩu |
| Môn học, phòng học | Toàn quyền | Xem | — |
| Lớp học, lịch học | Tạo, sửa, đóng lớp, phân công GV | Xem lớp và lịch dạy của mình | Xem lớp và lịch học của con |
| Hồ sơ học sinh | Toàn quyền | Xem học sinh lớp mình (không thấy học phí) | Xem hồ sơ con |
| Hồ sơ giáo viên | Toàn quyền | Xem, sửa hồ sơ bản thân | Xem tên, môn của GV dạy con |
| Ghi danh, chuyển lớp, bảo lưu | Toàn quyền | — | — |
| Điểm danh | Xem, sửa mọi buổi | Điểm danh buổi mình dạy | Xem |
| Báo nghỉ, học bù | Duyệt, xếp buổi học bù | Thấy danh sách báo nghỉ khi điểm danh | Tạo báo nghỉ, xem lịch bù |
| Nhận xét, bài tập, điểm kiểm tra | Xem | Tạo, sửa cho lớp mình dạy | Xem |
| Học phí | Toàn quyền | — | Xem phiếu thu, lịch sử đóng |
| Thông báo | Gửi toàn trung tâm / theo lớp | Gửi lớp mình dạy | Nhận |
| Tin nhắn | Nhắn với mọi gia đình | Nhắn với gia đình học sinh lớp mình | Nhắn với GV của con và Admin |
| Báo cáo | Toàn trung tâm, doanh thu, công nợ | Lớp mình dạy, số buổi đã dạy | Kết quả học tập của con |
| Cấu hình, nhật ký hệ thống | Toàn quyền | — | — |

## Khác biệt so với trường chính quy (không được làm)

- Không có năm học, khối, học kỳ cố định. Đơn vị quản lý là **lớp học thêm**: có ngày bắt đầu, ngày kết thúc, lịch cố định trong tuần.
- Không có giáo viên chủ nhiệm, xếp loại, rèn luyện, lên lớp, học bạ, công thức điểm trung bình theo thông tư.
- Học sinh có thể học **nhiều lớp, nhiều môn** cùng lúc; vào / nghỉ lớp bất kỳ lúc nào.
- **Học phí** là nghiệp vụ cốt lõi, gắn với số buổi học và điểm danh.

## Danh sách thực thể (chi tiết thuộc tính nằm ở file từng giai đoạn)

| Thực thể | Giai đoạn |
| --- | --- |
| User, Teacher, Student, AccountStudent, AuditLog | 1, 2 |
| Subject, Level, Room, Class, ClassSchedule, Enrollment | 2 |
| Session, Attendance, AbsenceNotice | 3 |
| FeePlan, Invoice, InvoiceLine, Payment | 4 |
| Comment, Homework, HomeworkResult, Test, TestScore | 5 |
| Announcement, Message | 6 |

## Quy tắc nghiệp vụ chung

| Mã | Quy tắc |
| --- | --- |
| BR-01 | Username duy nhất: giáo viên dùng SĐT hoặc email; tài khoản gia đình dùng SĐT phụ huynh |
| BR-02 | Đăng nhập sai 5 lần liên tiếp thì khóa tạm 15 phút |
| BR-14 | Không xóa cứng học sinh, giáo viên, lớp đã có dữ liệu; chỉ đổi trạng thái |
| BR-15 | Gia đình chỉ nhắn tin với giáo viên đang dạy một lớp của con mình |

(Các quy tắc BR-03…BR-13 nằm ở file giai đoạn tương ứng.)

## Yêu cầu phi chức năng

- **Bảo mật:** mật khẩu băm bcrypt, HTTPS, phiên đăng nhập có hạn, kiểm tra quyền ở mọi API.
- **Riêng tư:** dữ liệu học sinh là dữ liệu cá nhân của trẻ em; giáo viên không thấy học phí, gia đình không thấy học sinh khác.
- **Giao diện:** ưu tiên di động (responsive). Giáo viên điểm danh trên điện thoại trong dưới 1 phút cho lớp 20 học sinh.
- **Tiền tệ:** VNĐ, làm tròn đến 1.000 đ.
- **Truy vết:** mọi thao tác về tiền, điểm danh, điểm số, tài khoản ghi `AuditLog` (user, hành động, bảng, bản ghi, dữ liệu cũ/mới, thời điểm).
- **Cấu hình được (có giá trị mặc định):** hạn báo nghỉ, số buổi học bù tối đa/tháng/lớp (mặc định 2), thời hạn sửa điểm danh (mặc định 24 giờ), ngày lập phiếu thu hàng tháng.

## Công nghệ gợi ý (chọn một bộ, giữ nhất quán)

Frontend React hoặc Vue; backend Node.js (NestJS), Spring Boot hoặc Laravel; CSDL PostgreSQL hoặc MySQL; tác vụ định kỳ (cron) để sinh buổi học, lập phiếu thu, gửi nhắc nợ.
