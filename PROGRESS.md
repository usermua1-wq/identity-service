# Tiến độ

Đọc file này ở đầu mỗi phiên làm việc và cập nhật ở cuối phiên. Đặc tả ở `spec/`, hướng dẫn kỹ thuật ở `CLAUDE.md`.

## Trạng thái

| Giai đoạn | Trạng thái | Ghi chú |
| --- | --- | --- |
| 1. Nền tảng | ✅ Xong (2026-12-12), nhánh `phase-1` | Đạt 5/5 tiêu chí nghiệm thu, 95 test backend + 4 test frontend |
| 2. Lớp học, học sinh | ⏭️ Việc tiếp theo | Chưa bắt đầu |
| 3. Buổi học | Chưa bắt đầu | |
| 4. Học phí | Chưa bắt đầu | |
| 5. Học tập | Chưa bắt đầu | |
| 6. Hoàn thiện | Chưa bắt đầu | |

## Việc tiếp theo

1. Xem lại nhánh `phase-1` (chưa push, chưa merge vào `main`), rồi quyết định có merge không.
2. Bắt đầu giai đoạn 2: đọc `spec/00-context.md` và `spec/phase-2-lop-hoc-sinh.md`, lập kế hoạch và đợi người dùng đồng ý.

## Quyết định đã chốt (spec chưa nói rõ)

- **Username (BR-01, đã nới):** ADMIN dùng tên bất kỳ; TEACHER **và** FAMILY đều dùng SĐT hoặc email. Username được chuẩn hóa: email chuyển về chữ thường, SĐT bỏ khoảng trắng, dấu chấm, dấu gạch.
- **Hồ sơ:** `User` có `fullName`, `phone`, `email`, đều không bắt buộc. Hồ sơ giáo viên không cần tên trường; **học sinh (giai đoạn 2) phải có tên trường**.
- **Khóa tài khoản:** có 2 loại. Admin khóa (`status = LOCKED`) thì phải mở tay; khóa tạm do đăng nhập sai (`lockedUntil`) tự hết hạn. Admin mở khóa thì xóa cả hai. Admin không tự khóa được chính mình.
- **Mật khẩu tạm:** server tự sinh khi tạo tài khoản hoặc đặt lại mật khẩu, chỉ hiển thị cho Admin một lần, và người dùng bắt buộc đổi ở lần đăng nhập sau.
- **Bắt buộc đổi mật khẩu:** server chặn mọi API (403, mã 1012) trừ xem `/me`, đổi mật khẩu, đăng xuất và refresh.
- **Admin sửa tài khoản:** chỉ sửa thông tin liên hệ; **chưa cho sửa username và vai trò**. Hỏi lại nếu giai đoạn sau cần.
- **Nhật ký:** ghi bằng lời gọi `AuditService.record(...)` trong service, không dùng middleware tự động. Ngoài tạo và sửa còn ghi khóa, mở khóa, đặt lại mật khẩu, đổi mật khẩu và khóa tạm tự động (người thực hiện = hệ thống).
- **Frontend:** Vite + React + TypeScript + Ant Design. Thông báo lỗi tiếng Việt nằm ở `frontend/src/api/errors.ts`.
- **Cấu hình:** các số trong spec đặt ở `app.security.*` (5 lần, 15 phút, mật khẩu tối thiểu 8 ký tự).

## Chuẩn bị sẵn cho giai đoạn 2

- `DataScopeService` (`checkClassAccess`, `checkStudentAccess`): hiện chỉ ADMIN qua được. Giai đoạn 2 cần thêm phần tra cứu lớp được phân công cho giáo viên và học sinh được gắn (`AccountStudent`) cho tài khoản gia đình, rồi gọi ở mọi endpoint trả dữ liệu lớp hoặc học sinh.
- `SecurityConfig` đã có luật URL `/teacher/**` và `/family/**` theo vai trò.
- Viết `Phase2AcceptanceTest` theo mẫu `Phase1AcceptanceTest`.
- Mỗi thực thể mới cần ghi nhật ký thì tạo một record snapshot giống `UserSnapshot`, không ghi thẳng entity.

## Chạy thử demo

- Chạy: `./mvnw spring-boot:run` (cần MySQL) và `cd frontend && npm run dev`, rồi mở http://localhost:5173.
- Đã chạy thử trên Chrome ngày 2026-12-12 (đăng nhập, bị buộc đổi mật khẩu, tạo tài khoản, nhật ký, giáo viên bị chặn khỏi `/admin`, giao diện điện thoại): mọi bước chạy đúng. Trong lúc thử đã sửa 3 lỗi giao diện (header lệch dòng, form tạo và form sửa tài khoản trùng id ô nhập, khoảng trắng thừa trên tiêu đề Card) và thêm favicon.
- Tài khoản trong MySQL local sau khi demo: `admin` / `Admin@12345` (đã đổi khỏi mật khẩu mặc định) và giáo viên mẫu `0901234567` / `GiaoVien@123`.

## Tồn đọng / lưu ý

- MySQL local còn các bảng cũ `user`, `role`, `permission` và bảng nối của chúng, không còn dùng. Có thể xóa tay.
- `TEST_GUIDE.md`, `*_SUMMARY.md`, `COMPLETION_CHECKLIST.md`, `DOCUMENTATION_INDEX.md` ở thư mục gốc đã lỗi thời.
- Token chưa tự refresh ở frontend: hết hạn sau 1 giờ thì người dùng phải đăng nhập lại.
- HTTPS do reverse proxy đảm nhiệm khi triển khai, chưa cấu hình.
