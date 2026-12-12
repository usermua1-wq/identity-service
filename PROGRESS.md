# Tiến độ

Đọc file này ở đầu mỗi phiên làm việc và cập nhật ở cuối phiên. Đặc tả ở `spec/`, hướng dẫn kỹ thuật ở `CLAUDE.md`.

## Trạng thái

| Giai đoạn | Trạng thái | Ghi chú |
| --- | --- | --- |
| 1. Nền tảng | ✅ Xong (2026-12-12), nhánh `phase-1` | Đạt 5/5 tiêu chí nghiệm thu |
| 2. Lớp học, học sinh | ✅ Xong phần code (2026-12-12), nhánh `phase-2` (tách từ `phase-1`) | Đạt 6/6 tiêu chí nghiệm thu; 123 test backend + 7 test frontend. **Chưa xem giao diện trên trình duyệt** |
| 3. Buổi học | ⏭️ Việc tiếp theo | Chưa bắt đầu |
| 4. Học phí | Chưa bắt đầu | |
| 5. Học tập | Chưa bắt đầu | |
| 6. Hoàn thiện | Chưa bắt đầu | |

## Việc tiếp theo

1. Xem giao diện giai đoạn 2 trên trình duyệt. API đã chạy thử trên MySQL, nhưng chưa ai mở các màn hình mới.
2. Quyết định merge `phase-1` và `phase-2`. Kho chưa có nhánh `main`, chỉ có `master` và `develop`. Chưa push nhánh nào.
3. Giai đoạn 3: đọc `spec/phase-3-buoi-hoc.md`, lập kế hoạch và đợi người dùng đồng ý.

## Quyết định đã chốt (spec chưa nói rõ)

### Giai đoạn 1

- **Username (BR-01, đã nới):** ADMIN dùng tên bất kỳ; TEACHER **và** FAMILY đều dùng SĐT hoặc email. Username được chuẩn hóa: email chuyển về chữ thường, SĐT bỏ khoảng trắng, dấu chấm, dấu gạch.
- **Hồ sơ:** `User` có `fullName`, `phone`, `email`, đều không bắt buộc. Hồ sơ giáo viên không cần tên trường; **học sinh phải có tên trường**.
- **Khóa tài khoản:** có 2 loại. Admin khóa (`status = LOCKED`) thì phải mở tay; khóa tạm do đăng nhập sai (`lockedUntil`) tự hết hạn. Admin mở khóa thì xóa cả hai. Admin không tự khóa được chính mình.
- **Mật khẩu tạm:** server tự sinh khi tạo tài khoản hoặc đặt lại mật khẩu, chỉ hiển thị cho Admin một lần, và người dùng bắt buộc đổi ở lần đăng nhập sau.
- **Bắt buộc đổi mật khẩu:** server chặn mọi API (403, mã 1012) trừ xem `/me`, đổi mật khẩu, đăng xuất và refresh.
- **Admin sửa tài khoản:** chỉ sửa thông tin liên hệ; **chưa cho sửa username và vai trò**.
- **Nhật ký:** ghi bằng lời gọi `AuditService.record(...)` trong service, không dùng middleware tự động.
- **Frontend:** Vite + React + TypeScript + Ant Design. Thông báo lỗi tiếng Việt nằm ở `frontend/src/api/errors.ts`.
- **Cấu hình:** các số trong spec đặt ở `app.security.*` (5 lần, 15 phút, mật khẩu tối thiểu 8 ký tự).

### Giai đoạn 2 (người dùng chốt ngày 2026-12-12)

- **Tạo giáo viên thì tạo luôn tài khoản TEACHER.** Username là SĐT, nếu không có SĐT thì dùng email (phải có ít nhất một trong hai). Mật khẩu tạm chỉ hiện một lần. Họ tên, SĐT và email lưu trên `User` (không chép sang `Teacher`), nên giáo viên sửa qua `/me` và Admin sửa đều là cùng một dữ liệu.
- **Trạng thái lớp tự tính theo ngày.** Trước ngày bắt đầu là UPCOMING, từ ngày bắt đầu là ACTIVE. Chỉ CLOSED là do Admin bấm đóng lớp. Bảng chỉ lưu cột `closed`. Qua ngày kết thúc mà chưa đóng thì lớp vẫn ACTIVE.
- **BR-03, cách tính sĩ số:** TRIAL và ACTIVE chiếm chỗ và được tính khi kiểm tra trùng giờ. ON_HOLD (bảo lưu) nhả chỗ; khi học lại thì lớp phải còn chỗ và không được trùng giờ.
- **Giáo viên ngừng cộng tác:** hồ sơ chuyển INACTIVE và tài khoản bị khóa (LOCKED). Nếu giáo viên còn lớp chưa đóng thì **bắt buộc** chọn giáo viên thay thế cho từng lớp ngay trong cùng thao tác. Giáo viên thay thế phải đang cộng tác, dạy được môn của lớp và không bị trùng giờ theo BR-04. "Cộng tác lại" thì mở khóa tài khoản.

### Giai đoạn 2 (tôi tự đặt mặc định khi lập kế hoạch, người dùng đã đồng ý)

- Ngày kết thúc lớp là bắt buộc. Sĩ số tối đa không được vượt sức chứa phòng. Thứ trong tuần đánh số 2..8, với 8 là Chủ nhật.
- Giảm học phí lưu ở `Enrollment.discountPercent` (0..100), giai đoạn 4 mới dùng.
- Giáo viên thấy học sinh lớp mình gồm: mã, tên, ngày sinh, trường, lớp ở trường, tên và SĐT phụ huynh, trạng thái ghi danh. Giáo viên không thấy mức giảm phí và ghi chú nội bộ. Gia đình thấy tên giáo viên và môn, không thấy ghi chú nội bộ.
- Sửa lịch hoặc ngày của lớp thì kiểm tra lại BR-04, và kiểm tra BR-03 cho mọi học sinh đang học lớp đó.

### Giai đoạn 2 (tôi tự quyết khi viết code, chưa hỏi người dùng; hãy xem lại)

- **Kiểm tra trùng giờ:** hai lớp chỉ tính là trùng khi cùng thứ, khung giờ chồng nhau (19:30 kết thúc thì 19:30 bắt đầu không tính là trùng) **và** thứ đó rơi vào khoảng ngày mà cả hai lớp cùng mở. Lớp đã đóng không tính.
- **Môn của lớp phải nằm trong danh sách "môn dạy được" của giáo viên** (mã 1041). Chỉ kiểm tra khi đổi giáo viên hoặc đổi môn.
- **Đóng lớp:** mọi ghi danh còn lại (học thử, đang học, bảo lưu) chuyển sang LEFT, ngày nghỉ là hôm nay. Lớp đã đóng không mở lại và không sửa được.
- **Chuyển lớp:** ghi danh mới giữ trạng thái học thử nếu ghi danh cũ là học thử, còn lại là ACTIVE. Mức giảm phí được giữ nguyên. Ghi danh mới lưu `transferredFromId` trỏ về ghi danh cũ.
- **Học sinh ngừng học (INACTIVE)** chỉ được khi không còn ghi danh nào ở trạng thái học thử, đang học hoặc bảo lưu (mã 1045). Học sinh ngừng học thì không ghi danh được nữa.
- **Mã học sinh** do server tự sinh: `HS00001`, `HS00002`, ...
- **Danh mục:** chỉ xóa được môn, cấp độ, phòng khi chưa có lớp hoặc giáo viên nào dùng. Không giảm được sức chứa phòng xuống dưới sĩ số tối đa của một lớp đang mở trong phòng đó.
- **Phạm vi dữ liệu:** id không tồn tại trả 403 giống như id của người khác, để không dò được id. Giáo viên thấy học sinh đang học thử, đang học hoặc bảo lưu ở lớp mình. Gia đình xem được lớp mà con mình đang học hoặc đã từng học.
- **Thông báo trùng giờ, đủ sĩ số, thiếu giáo viên thay thế** (mã 1030–1033 và 1044): server viết sẵn bằng tiếng Việt, kèm tên lớp, thứ và giờ. Frontend hiện nguyên văn.
- Giáo viên được xem danh sách môn và phòng (`/teacher/subjects`, `/teacher/rooms`), theo ma trận quyền.

## Giai đoạn 2: đã làm gì

- **Backend:** entity `Subject`, `Level`, `Room`, `Teacher`, `Student`, `AccountStudent`, `Clazz` (bảng `classes`), `ClassSchedule`, `Enrollment`. Service `CatalogService`, `TeacherService`, `StudentService`, `ClassService`, `EnrollmentService`, `TeacherPortalService`, `FamilyPortalService`. Logic BR-03 và BR-04 nằm ở `ScheduleRules` và `Schedules`. `DefaultDataScopeService` đã tra cứu thật theo vai trò. Snapshot cho nhật ký nằm ở `AuditSnapshots`. Mã lỗi mới từ 1021 đến 1050.
- **API:**
  - `/admin/subjects|levels|rooms`
  - `/admin/teachers` (kèm `/deactivate` và `/activate`)
  - `/admin/students` (kèm `/enrollments`, `/accounts`, `/account-suggestions`, `/accounts/new`)
  - `/admin/classes` (kèm `/close` và `/students?history=`)
  - `/admin/timetable`
  - `/admin/enrollments` (kèm `/activate`, `/hold`, `/resume`, `/leave`, `/transfer`, `/discount`)
  - `/teacher/profile|classes|classes/{id}|classes/{id}/students|subjects|rooms`
  - `/family/students|students/{id}|students/{id}/classes`
- **Frontend:**
  - Admin: Lớp học (danh sách, chi tiết), Học sinh (danh sách, chi tiết, ghi danh, tài khoản gia đình), Giáo viên, Lịch tổng, Danh mục.
  - Giáo viên: Lớp của tôi, Danh sách học sinh lớp.
  - Gia đình: Chọn học sinh và Lớp đang học.
  - `vite.config.ts` đọc biến `BACKEND_URL` để đổi địa chỉ backend mà proxy trỏ tới.
- **Kết quả các tiêu chí nghiệm thu** (`Phase2AcceptanceTest`, mỗi tiêu chí một lớp `@Nested`):
  1. ✅ Tạo được lớp học T2, T4, T6 lúc 18:00–19:30. Lớp thứ hai trùng phòng bị từ chối (mã 1031), trùng giáo viên bị từ chối (mã 1030).
  2. ✅ Ghi danh vào lớp đã đủ sĩ số hoặc bị trùng giờ đều bị từ chối, kèm thông báo nêu rõ lớp và giờ.
  3. ✅ Chuyển lớp giữ ghi danh cũ (LEFT, có `leftAt`) và tạo ghi danh mới (có `transferredFromId`).
  4. ✅ Giáo viên A gọi API lớp hoặc học sinh của giáo viên B thì nhận 403.
  5. ✅ Tài khoản gia đình gắn 2 học sinh thấy cả hai, còn học sinh khác thì nhận 403.
  6. ✅ Mọi thay đổi đều ghi `AuditLog` với giá trị cũ và mới. Thao tác bị từ chối thì không ghi dòng nào.
- **Chạy thử trên MySQL:** đã tạo dữ liệu mẫu qua API, mọi lệnh đúng như mong đợi. Dữ liệu mẫu gồm 2 môn, 2 cấp độ, 2 phòng, 2 giáo viên, 2 lớp, 2 học sinh và tài khoản gia đình `0912345001`. Mật khẩu tạm của giáo viên và gia đình chưa đổi; Admin đặt lại mật khẩu nếu cần đăng nhập thử.

## Chạy thử demo

- Chạy: `./mvnw spring-boot:run` (cần MySQL) và `cd frontend && npm run dev`, rồi mở http://localhost:5173.
- Vite 8 chỉ cho chạy một dev server cho mỗi dự án. Muốn chạy song song với server đang chạy thì build rồi dùng `BACKEND_URL=http://localhost:8081 npx vite preview --port 5174`, với backend chạy kèm `-Dspring-boot.run.arguments=--server.port=8081`.
- Tài khoản Admin trong MySQL local: `admin` / `Admin@12345`.

## Tồn đọng / lưu ý

- Chưa có import Excel. Spec cho phép làm cuối giai đoạn 2 nếu còn thời gian.
- MySQL local còn các bảng cũ `user`, `role`, `permission` và bảng nối của chúng, không còn dùng. Có thể xóa tay.
- `TEST_GUIDE.md`, `*_SUMMARY.md`, `COMPLETION_CHECKLIST.md`, `DOCUMENTATION_INDEX.md` ở thư mục gốc đã lỗi thời.
- Token chưa tự refresh ở frontend: hết hạn sau 1 giờ thì người dùng phải đăng nhập lại.
- HTTPS do reverse proxy đảm nhiệm khi triển khai, chưa cấu hình.
