# Tiến độ

Đọc file này ở đầu mỗi phiên làm việc và cập nhật ở cuối phiên. Đặc tả ở `docs/spec/`, hướng dẫn kỹ thuật ở `CLAUDE.md`.

## ⭐ Tài khoản chạy thử (MySQL local, cập nhật 2026-12-18)

> **Mở http://localhost:5173.** Ngày 2026-12-18 dữ liệu đã được **xóa sạch làm lại** theo yêu cầu (bản sao lưu trước khi xóa: `backups/before-reset-2026-12-18.sql`, không có trong git). Chỉ còn tài khoản Admin; danh mục (môn, cấp độ, phòng, trường) và cấu hình vẫn giữ. Dữ liệu mẫu tự nạp đã tắt (`app.demo-data.enabled: false`).

| Vai trò | Tên đăng nhập | Mật khẩu | Ghi chú |
| --- | --- | --- | --- |
| **ADMIN** | **`admin`** | **`Admin@12345`** | Quản trị toàn bộ. Tạo giáo viên ở Đào tạo → Giáo viên, học sinh ở Đào tạo → Học sinh. |

## Trạng thái

| Giai đoạn | Trạng thái | Ghi chú |
| --- | --- | --- |
| 1. Nền tảng | ✅ Xong (2026-12-12), nhánh `phase-1` | Đạt 5/5 tiêu chí nghiệm thu |
| 2. Lớp học, học sinh | ✅ Xong phần code (2026-12-12), nhánh `phase-2` (tách từ `phase-1`) | Đạt 6/6 tiêu chí nghiệm thu; 123 test backend + 7 test frontend. **Chưa xem giao diện trên trình duyệt** |
| 3. Buổi học | ✅ Xong phần code (2026-12-12), nhánh `phase-3` (tách từ `phase-2`) | Đạt 6/7 tiêu chí tự động; tiêu chí "điểm danh 20 học sinh dưới 1 phút" cần thử tay trên điện thoại. 183 test backend + 9 test frontend. **Chưa xem giao diện trên trình duyệt** |
| 4. Học phí | ✅ Xong phần code (2026-12-12), nhánh `phase-4` (tách từ `develop`) | Đạt 7/7 tiêu chí nghiệm thu; 199 test backend + 11 test frontend. **Chưa xem giao diện trên trình duyệt** |
| 5. Học tập | ✅ Xong phần code (2026-12-12), nhánh `phase-5` (tách từ `develop`) | Đạt 5/5 tiêu chí nghiệm thu; 209 test backend + 14 test frontend. **Chưa xem giao diện trên trình duyệt** |
| 6. Hoàn thiện | ✅ Xong phần code (2026-12-12), nhánh `phase-6` (tách từ `develop`) | Đạt 6/6 tiêu chí nghiệm thu; 181 test backend + 14 test frontend. **Chưa xem giao diện trên trình duyệt** |

Số test ghi ở các dòng giai đoạn 4 và 5 (199, 209) bị đếm dư. Đếm lại ngày 2026-12-12 (so với HEAD, không test nào bị mất): sau giai đoạn 5 có 167 test, sau giai đoạn 6 có 181.

## Việc tiếp theo

1. Xem giao diện giai đoạn 2–5 trên trình duyệt (giai đoạn 5: giáo viên giao bài, nhập điểm cả lớp, công bố, nhận xét sau buổi trên điện thoại; gia đình xem biểu đồ tiến bộ), nhất là màn điểm danh trên điện thoại (bấm thử 20 học sinh, đo thời gian).
2. Đã merge (fast-forward) giai đoạn 1–4 vào `develop` và push `develop`, `phase-3`, `phase-4` lên remote `origin` (`https://github.com/usermua1-wq/identity-service.git`) (2026-12-12). Nhánh `phase-1`, `phase-2` chỉ có ở máy. Các giai đoạn sau tách nhánh từ `develop`.
3. Xem lại các quyết định "tôi tự quyết" của giai đoạn 3, 4 và 5 ở dưới.
4. Đã merge (fast-forward) giai đoạn 5 vào `develop` và push `develop`, `phase-5` lên remote `origin` (2026-12-12).
5. Đã merge (fast-forward) giai đoạn 6 vào `develop` và push `develop`, `phase-6` lên remote `origin` (2026-12-12). Xem giao diện: gửi thông báo (hẹn giờ, xem tỉ lệ đã đọc), tin nhắn trên điện thoại, Cấu hình, Sao lưu, Báo cáo kèm nút Xuất Excel.
6. Muốn gửi email thật: điền `spring.mail.*` (máy chủ SMTP) trong `application.yaml` và đặt `app.mail.enabled: true`.
7. Còn để sau: import Excel học sinh / giáo viên (người dùng chọn để sau).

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

- **Cấp độ của học sinh (thêm ngoài spec, người dùng chốt ngày 2026-12-13):** `Student` có thêm `level` (tùy chọn, chọn từ danh mục cấp độ), nhập trên form học sinh. Ghi danh từ màn lớp mặc định chỉ liệt kê học sinh cùng cấp độ với lớp, có công tắc để xem tất cả (học sinh chưa đặt cấp độ chỉ hiện khi tắt lọc). `GET /admin/students` nhận thêm `levelId`. Cấp độ đang được học sinh dùng thì không xóa được.
- **Danh mục trường học (thêm ngoài spec, người dùng chốt ngày 2026-12-13):** không còn nhập tên trường tự do ở bất kỳ đâu. Admin quản lý danh sách ở **Danh mục → Trường học** (`/admin/schools`, tên không trùng, đang có học sinh thì không xóa được). `Student.school` trỏ tới `School` (cột `school_id`, bắt buộc ở service). Lúc khởi động, `SchoolBackfill` tạo trường từ cột chữ cũ `students.school` và gắn học sinh vào, rồi cho cột cũ nhận null (cột cũ vẫn giữ, không xóa dữ liệu). API trả `schoolId` và `school` (tên), nên màn giáo viên và gia đình không đổi.
- **Trang Tổng quan của Admin (thêm ngoài spec, người dùng yêu cầu ngày 2026-12-13):** biểu đồ tròn (SVG thuần) số học sinh đang học (ACTIVE) theo khối 6–12, mỗi khối một màu cầu vồng theo thứ tự đỏ → tím; học sinh không có khối 6–12 gộp vào "Khác" (xám). Khối lấy từ số đầu tiên trong ô chữ "Lớp ở trường" (`DashboardService.gradeOf`), vì trường này vẫn là chữ tự do. API `GET /admin/dashboard/students-by-grade`. Đã thêm 87 học sinh mẫu (10–17 em mỗi khối 6–12) vào MariaDB qua API.
- **Cấp học của môn (thêm ngoài spec, người dùng yêu cầu ngày 2026-12-13):** `Subject.grade` (enum `SubjectGrade`: THCS, THPT; để trống = môn chung). Tên môn chỉ cần không trùng trong cùng cấp học (khóa `uk_subjects_name_grade`), nên "Ngữ văn" có ở cả THCS và THPT. `SubjectNameIndexFix` gỡ khóa duy nhất cũ trên `subjects.name` trong MySQL/MariaDB lúc khởi động. Ô chọn môn hiện "Tên (THCS)". Đã nhập 12 môn THCS và 15 môn THPT theo danh sách người dùng gửi (bỏ phần ghi chú trong ngoặc của Ngoại ngữ 1/2, viết "Ngữ văn" thống nhất); môn "Toán" cũ thành THCS, "Vật lý" cũ thành THPT.
- **Cấp học của cấp độ và form Mở lớp (người dùng yêu cầu ngày 2026-12-13):** `Level.grade` (THCS/THPT, tùy chọn, sửa ở Danh mục → Cấp độ). Dữ liệu: Lớp 6–9 và Luyện thi vào 10 là THCS; Lớp 10–12 và Đại học là THPT. Form Mở lớp: chọn Cấp độ trước, rồi mới mở ô Môn (chỉ môn cùng cấp học hoặc môn chung) và Giáo viên (dạy được môn đó). Server cũng chặn (1096) khi tạo lớp, hoặc khi sửa lớp mà đổi môn/cấp độ; lớp cũ không bị kiểm lại. Lớp "Lý 9 – Ca tối" có sẵn đang là Lớp 9 (THCS) + Vật lý (THPT), giữ nguyên.
- **Popup ghi danh từ lớp (người dùng chốt ngày 2026-12-13):** bỏ công tắc lọc. Popup hiện nhãn cấp độ của lớp và chỉ liệt kê học sinh có cấp độ cùng cấp học (GRADE) với cấp độ lớp, qua tham số `levelGrade` của `GET /admin/students`; cấp độ chưa có GRADE thì lọc đúng cấp độ đó. Học sinh chưa đặt cấp độ không hiện.
- **Dữ liệu mẫu tự nạp khi khởi động (người dùng yêu cầu ngày 2026-12-13):** `DemoDataSeeder`, bật bằng `app.demo-data.enabled` (mặc định `true` trong `application.yaml`, tắt trong test). Máy khác pull về và chạy backend sẽ tự có: 2 trường, 9 cấp độ có GRADE, 27 môn THCS/THPT, học sinh lớp 6–12 (10–17 em mỗi khối, tên cố định theo seed), phòng P201–P206, 8 giáo viên và 16 lớp (lịch không trùng, mỗi lớp mới nhận tối đa 10 học sinh cùng cấp độ chưa có lớp nào, có sẵn buổi học sắp tới). Chỉ thêm phần còn thiếu, không tạo trùng, không ghi nhật ký audit. Trên máy thật phải đặt `enabled: false`.
- **Đăng ký giờ dạy và mở lớp từ đăng ký (người dùng chốt ngày 2026-12-18):** giáo viên tự đăng ký giờ dạy (cổng giáo viên → Đăng ký giờ dạy): cấp độ, môn mình dạy được (cùng cấp học với cấp độ), giờ bắt đầu – kết thúc, các thứ trong tuần (mỗi thứ = 1 buổi/tuần) và khoảng ngày; ngày bắt đầu không trước hôm nay, ngày kết thúc ≤ hôm nay + 3 tháng (`app.sessions.registration-months-ahead`); không được trùng giờ với đăng ký khác của chính mình (1102). Admin xem đăng ký của mọi giáo viên, đăng ký thay được (Lịch & buổi học → Đăng ký giờ dạy). **Mở lớp** giờ chọn một đăng ký: giáo viên, môn, cấp độ, ngày và lịch tuần lấy từ đó; Admin chỉ nhập tên lớp, phòng, sĩ số. 1 đăng ký = 1 lớp; đăng ký đã mở lớp không sửa/xóa được; đăng ký hết hạn không mở lớp được. **Sửa lớp** chỉ đổi tên, phòng, sĩ số. Màn Buổi học giữ nguyên. Entity `TeachingRegistration` (bảng `teaching_registrations`, `teaching_registration_days`), lỗi 1098–1103. Các test giai đoạn 2–6 vẫn mô tả lớp kiểu cũ; `TestRegistrations` đổi body đó thành một đăng ký ghi thẳng vào DB rồi mở lớp từ đăng ký.
- **Xóa sạch dữ liệu (người dùng chốt ngày 2026-12-18):** xóa mọi lớp, buổi học, ghi danh, điểm danh, báo nghỉ, nhận xét, bài tập, điểm, phiếu thu, thanh toán, thông báo, tin nhắn, học sinh, giáo viên và tài khoản giáo viên/phụ huynh (ngoại lệ một lần với BR-14 "không xóa tài khoản"). Giữ Admin, danh mục, cấu hình, nhật ký. Sao lưu trước ở `backups/before-reset-2026-12-18.sql`. Dữ liệu mẫu tự nạp tắt hẳn.
- **Một học sinh chỉ một tài khoản gia đình (người dùng chốt ngày 2026-12-16):** học sinh đã gắn tài khoản thì không gắn thêm được (lỗi 1097), phải bỏ gắn trước. Một tài khoản vẫn gắn được nhiều con (anh chị em). Dữ liệu cũ có học sinh gắn 2 tài khoản thì giữ nguyên, Admin tự gỡ bớt. Màn chi tiết học sinh bỏ nút "Tạo tài khoản mới"; tài khoản gia đình tạo ở màn Tài khoản. API `POST /admin/students/{id}/accounts/new` vẫn còn (test dùng) và cũng chặn theo quy tắc này.
- **Chi tiết mở dạng popup (người dùng yêu cầu ngày 2026-12-16):** các trang chi tiết mở từ trong app hiện trong popup rộng (`components/DetailModal`, danh sách `DETAIL_ROUTES` trong `App.tsx`), màn phía sau tải lại khi đóng. Mở thẳng đường dẫn vẫn là trang đầy đủ; biên lai luôn là trang riêng để in.
- **Mở màn hình theo tab (người dùng yêu cầu ngày 2026-12-23):** mỗi menu mở ra một tab phía trên nội dung (áp dụng cho cả ba vai trò và điện thoại). Bấm menu của màn đã mở thì quay lại tab đó, ở đầu trang; menu dọc luôn hiện khi cuộn. Tôi tự quyết: bấm trên thanh tab thì về đúng vị trí cuộn cũ; tab giữ bộ lọc và nội dung đang nhập, dữ liệu tự tải lại khi quay lại tab; tab cuối cùng không đóng được; tải lại trình duyệt hoặc đăng xuất thì mất các tab; chi tiết vẫn mở bằng popup.
- **Làm nổi tab và bảng (người dùng yêu cầu ngày 2026-12-23, ảnh `docs/Picture/highlight.png`):** tab đang mở nền xanh chữ trắng, tab khác xanh nhạt có viền; mọi bảng có tiêu đề nền xanh nhạt và viền quanh từng ô. Màu do tôi chọn theo màu xanh chính của Ant Design.
- **Kiểu tab mới (người dùng yêu cầu ngày 2026-12-24, theo ảnh mẫu):** cạnh phải xiên, tab đang mở nền trắng chữ xanh đậm, tab khác xám, nút đóng tròn. Thay màu tab ở dòng trên; bảng giữ nguyên.
- **Mọi dropdown gõ để tìm được** (người dùng yêu cầu ngày 2026-12-13): dùng `components/Select`, tìm theo nhãn, không phân biệt hoa thường và dấu. Có test chặn import `Select` thẳng từ antd.
- **Cấp độ Lớp 6–12 và Đại học** đã thêm vào dữ liệu (người dùng yêu cầu ngày 2026-12-13); "Luyện thi vào 10" đã có nên không thêm bản trùng. Học sinh được gán cấp độ "Lớp N" theo khối ở trường. Danh sách cấp độ sắp theo số tự nhiên ("Lớp 6" trước "Lớp 10").
- **Lọc danh sách học sinh (2026-12-13):** thêm lọc theo cấp độ, trường (`schoolId`) và năm sinh (`birthYear`). Học sinh không có ngày sinh không khớp năm nào.
- **Ghi danh nhiều học sinh một lần (2026-12-13):** màn lớp mở bảng học sinh có cột chọn. Frontend gọi `POST /admin/enrollments` lần lượt cho từng em (không có API hàng loạt), nên em nào hợp lệ thì vào lớp, em nào lỗi (BR-03, đã trong lớp…) thì báo lý do riêng, không theo kiểu tất cả hoặc không.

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

### Giai đoạn 3 (người dùng chốt ngày 2026-12-12)

- **BR-07, giới hạn buổi bù** (mặc định 2) tính **theo từng học sinh, từng lớp, theo tháng của buổi nghỉ**.
- **BR-05, 24 giờ** tính **từ giờ kết thúc buổi**. Admin sửa được bất cứ lúc nào.
- **Học bù sang lớp khác:** chỉ cần **cùng môn** (cấp độ có thể khác), buổi chưa diễn ra và phòng còn chỗ.
- Cảnh báo vắng không báo chỉ hiện trong web (bảng `notifications`), theo phần "Ngoài phạm vi".

### Giai đoạn 3 (tôi tự quyết khi viết code, chưa hỏi người dùng; hãy xem lại)

- **Sinh buổi:** job chạy mỗi đêm lúc 1h và một lần khi khởi động server, sinh trước 4 tuần (`app.sessions.*`). Tạo lớp thì sinh ngay. Mỗi buổi nhớ "khung giờ gốc" (`originDate`, `originStartTime`), nên chạy lại không tạo trùng kể cả khi buổi đã bị dời hay hủy.
- **Sửa lớp:** buổi sắp tới (chưa bắt đầu, còn SCHEDULED) theo giáo viên, phòng và giờ kết thúc mới, trừ buổi đã được đặt dạy thay, đổi phòng hay dời giờ riêng. Buổi thuộc khung giờ bị bỏ thì bị xóa, hoặc chuyển CANCELLED nếu đã có điểm danh hay báo nghỉ trỏ vào. **Đóng lớp** thì hủy các buổi sắp tới. **Giáo viên ngừng cộng tác** thì buổi sắp tới (kể cả buổi dạy thay) về giáo viên mới của lớp.
- **Danh sách điểm danh của một buổi:** học sinh đã vào lớp trước ngày đó, chưa nghỉ, không bảo lưu từ trước ngày đó (thêm cột `Enrollment.heldAt`); cộng học sinh học bù; cộng ai đã có điểm danh. Buổi bù "không cả lớp" chỉ có học sinh được xếp bù.
- **Ai điểm danh:** chỉ giáo viên dạy buổi đó (giáo viên dạy thay, nếu có). Giáo viên của lớp vẫn xem được buổi dạy thay nhưng không điểm danh. Chỉ điểm danh được khi buổi đã bắt đầu. Đóng buổi (ghi nội dung, chuyển DONE) cũng vậy.
- **Học sinh đã báo nghỉ:** ô điểm danh điền sẵn "Vắng có báo" nhưng giáo viên vẫn đổi được (ví dụ học sinh vẫn đến). Chưa lưu thì chưa có gì trong cơ sở dữ liệu.
- **Báo nghỉ:** được trước giờ bắt đầu buổi (khoảng báo trước `absence-notice-lead` mặc định 0 phút); hủy báo nghỉ cũng chỉ trước giờ bắt đầu. Hủy báo nghỉ thì bỏ luôn buổi bù đã xếp.
- **Xếp bù:** chỉ cho báo nghỉ còn hiệu lực; nếu buổi nghỉ đã điểm danh thì phải là "Vắng có báo". "Còn chỗ" = số học sinh trong danh sách buổi đó < sức chứa phòng. Gợi ý buổi bù trong 8 tuần tới, bỏ các buổi học sinh đã có mặt. Xếp và bỏ bù đều gửi thông báo cho gia đình.
- **Kiểm tra trùng lịch cho từng buổi** (dời buổi, dạy thay, buổi bù): so với các buổi khác cùng ngày **và** khung giờ cố định của lớp chưa sinh buổi. Ngược lại, khi tạo hay sửa lớp, BR-04 vẫn chỉ so với lịch cố định của lớp khác, **chưa so với buổi bù hay buổi đã dời**.
- **Báo cáo số buổi dạy** đếm buổi DONE theo người thực dạy (giáo viên dạy thay được tính). Tỉ lệ đi học = (có mặt + muộn) / số lượt đã điểm danh.
- Chuông thông báo có cho mọi vai trò (`/me/notifications`), cập nhật mỗi phút.

### Giai đoạn 4 (người dùng chốt ngày 2026-12-12)

- **Thu trước:** phiếu tháng M lập ngày 1 của tháng M theo lịch học dự kiến của tháng. Những gì đổi sau đó (buổi hủy không bù, vào lớp, bảo lưu, nghỉ học) được tính bù bằng dòng "Điều chỉnh tháng trước" tự động ở phiếu tháng sau.
- **Không có học phí theo khóa** ("học theo tháng, không theo khóa"): chỉ có `MONTHLY` (theo tháng) và `PER_SESSION` (theo buổi).
- **Nợ cũ dồn sang phiếu mới:** khi phát hành phiếu tháng sau, số còn nợ của phiếu cũ thành "Nợ kỳ trước"; phiếu cũ bị khóa (thu tiền ở phiếu mới nhất). Công nợ = số còn lại của phiếu mới nhất của mỗi học sinh, nên không tính trùng.

### Giai đoạn 4 (tôi tự quyết khi viết code, chưa hỏi người dùng; hãy xem lại)

- **Theo tháng:** đơn giá × số buổi được tính / số buổi dự kiến trong tháng (đếm theo lịch cố định), làm tròn đến 1.000 đ (`app.fees.round-to`). Buổi được tính = buổi REGULAR không bị hủy, hoặc buổi bù cả lớp, trong khoảng học sinh đang học. Vắng mặt vẫn tính. Không vượt quá đơn giá tháng.
- **Theo buổi:** cộng giá từng buổi, theo mức phí có hiệu lực ngày của buổi. Theo tháng: mức phí có hiệu lực ngày 1 (không có thì mức đầu tiên bắt đầu trong tháng).
- **Mức phí** đổi bằng cách thêm mức mới từ một ngày; mức đã có hiệu lực không xóa được (1067), để phiếu cũ vẫn giải thích được. Lớp chưa có mức phí thì không lập phiếu, và màn lập phiếu báo tên lớp.
- **Học thử không tính phí.** Học phí bắt đầu từ ngày vào lớp (ghi danh chính thức) hoặc ngày chuyển sang chính thức (cột `Enrollment.billableFrom`). Ghi danh cũ (trước giai đoạn 4) được điền `billableFrom = joinedAt` lúc khởi động (`BillableFromBackfill`).
- **Bảo lưu** ghi lịch sử ở bảng `enrollment_holds` để tính đúng các tháng sau. Bảo lưu cả tháng thì không có dòng phí.
- **Giảm giá** theo phần trăm trên từng ghi danh, có lý do (anh chị em, học bổng, đóng trước, khác), làm tròn đến 1.000 đ.
- **Phiếu nháp** (DRAFT): lập lại bao nhiêu lần cũng được (tính lại, giữ dòng điều chỉnh tay); gia đình không thấy. **Phát hành** thì gửi thông báo, hạn đóng = ngày phát hành + 10 ngày (`app.fees.due-days`). Job ngày 1 lúc 2h chỉ lập nháp, Admin kiểm rồi phát hành.
- **Không xóa phiếu:** chỉ "Hủy phiếu" (VOID, cần lý do), và không hủy được khi đã có thanh toán (1070). Mọi điều chỉnh là dòng có lý do và ghi nhật ký (BR-13).
- **Thu tiền:** thu nhiều lần, không vượt số còn lại (1072); mỗi lần có biên lai riêng (BL00001…) để in. Số âm (tiền thừa) chuyển sang phiếu sau như nợ âm.
- **Quá hạn:** job 7h30 hằng ngày chuyển phiếu quá hạn sang OVERDUE và gửi nhắc một lần. Admin nhắc thêm ở màn Công nợ (chọn từng phiếu hoặc tất cả).
- **Doanh thu tháng:** học phí đã phát hành của tháng (sau giảm giá, gồm cả phần điều chỉnh của tháng đó) và tiền thực thu trong tháng.
- Thông tin chuyển khoản lấy từ `app.fees.bank-*`; nội dung chuyển khoản là `HP {mã phiếu} {mã học sinh}`.

### Giai đoạn 5 (người dùng chốt ngày 2026-12-12)

- **Tệp bài tập** chỉ là **đường link** (Google Drive…), không tải tệp lên server.
- **Cảnh báo điểm thấp:** điểm đã công bố dưới **50% thang điểm** (`app.learning.low-score-percent`). Gửi lúc công bố, hoặc khi sửa điểm đã công bố xuống dưới ngưỡng.
- **Cảnh báo bài tập:** chỉ khi giáo viên **đánh dấu "Chưa làm"** từ ngày hết hạn trở đi; học sinh chưa được chấm thì không báo. Mỗi bài, mỗi học sinh báo một lần.
- **Câu nhận xét mẫu** cố định trong cấu hình (`app.learning.comment-templates`), không sửa trên giao diện.

### Giai đoạn 5 (tôi tự quyết khi viết code, chưa hỏi người dùng; hãy xem lại)

- **Nhận xét** có thêm cột `class_id` (spec không có) để nhận xét tháng tách theo lớp: học sinh học hai lớp nhận hai nhận xét tháng. Một học sinh có tối đa một nhận xét cho mỗi buổi và một nhận xét tháng cho mỗi lớp; để trống nội dung rồi lưu là xóa. Nhận xét hiện cho gia đình ngay khi lưu.
- **Ai viết:** nhận xét sau buổi do người dạy buổi đó (kể cả dạy thay), chỉ sau giờ bắt đầu buổi và buổi không bị hủy; giáo viên của lớp vẫn xem được. Bài tập, bài kiểm tra, nhận xét tháng chỉ do giáo viên của lớp. Admin chỉ xem.
- **Học sinh trên danh sách:** bài kiểm tra theo ai có mặt trong lớp vào ngày kiểm tra; bài tập theo ngày giao; nhận xét tháng theo ai học trong tháng. Ai đã có dữ liệu thì luôn còn trên danh sách (kể cả đã nghỉ lớp).
- **Điểm:** lưu và nhập tối đa 1 chữ số thập phân (7,25 bị từ chối, mã 1078), từ 0 đến thang điểm. Thang điểm từ trên 0 đến 1000; không hạ thang điểm xuống dưới điểm đã nhập. Điểm bài tập (không bắt buộc) dùng thang 10.
- **Công bố** là một chiều (không bỏ công bố). Công bố gửi thông báo "Có điểm kiểm tra" cho từng gia đình có điểm (hoặc "Điểm thấp" nếu dưới ngưỡng). Sau công bố, mọi thay đổi (sửa, thêm, xóa điểm) ghi nhật ký và báo "Điểm đã được sửa". Điểm nháp cũng được ghi nhật ký nhưng không báo ai.
- **Xóa:** chỉ xóa được bài kiểm tra chưa công bố, và bài tập chưa đánh dấu cho học sinh nào.
- **Biểu đồ tiến bộ:** mỗi lớp một đường, quy điểm về thang 10, xếp theo ngày kiểm tra (cùng ngày thì theo thứ tự tạo). Tự vẽ SVG, không thêm thư viện.
- **Thống kê giáo viên:** điểm mọi bài của lớp (cả nháp, có đánh dấu), số buổi vắng trong tháng (vắng có báo và không báo), "vắng nhiều" khi từ 3 buổi (`app.learning.frequent-absences`), số buổi đã dạy trong tháng (DONE, mọi lớp, kể cả dạy thay).
- **Nhật ký buổi học** của gia đình: các buổi trong tháng đã bắt đầu và không bị hủy, kèm nội dung buổi, điểm danh và nhận xét.
- Hạn nộp bài tập không được trước ngày giao (mã 1036).

### Giai đoạn 6 (người dùng chốt ngày 2026-12-12)

- **Sao lưu:** Admin bấm nút để sao lưu và tải về tệp `.sql` (mysqldump); server còn tự sao lưu mỗi đêm vào thư mục `backups/`, giữ 7 bản gần nhất. **Khôi phục làm tay** bằng lệnh `mysql`, không có nút khôi phục.
- **Email:** có gửi email (SMTP) bên cạnh thông báo trong web; bật/tắt bằng `app.mail.enabled` (mặc định tắt cho tới khi có SMTP thật).
- **Import Excel:** để sau, không làm ở giai đoạn 6.
- **Thông báo "toàn trung tâm":** Admin chọn người nhận khi gửi: gia đình, giáo viên, hoặc cả hai.

### Giai đoạn 6 (tôi tự quyết khi viết code, chưa hỏi người dùng; hãy xem lại)

- **Người nhận thông báo** được chốt lúc gửi (bảng `announcement_recipients`, là "AnnouncementRead" của spec), nên tỉ lệ đã đọc không đổi khi lớp thay đổi sau đó. Không gửi cho chính người gửi.
  - Theo lớp / theo môn: gia đình có con **đang** học lớp đó (học thử, đang học, bảo lưu); học sinh đã nghỉ không nhận. Theo môn là mọi lớp chưa đóng của môn đó.
  - "Còn nợ": gia đình có phiếu mới nhất còn nợ (cùng cách tính với màn Công nợ), kể cả học sinh đã nghỉ.
  - Toàn trung tâm: gia đình có con đang học, và/hoặc giáo viên đang cộng tác.
  - Chỉ tài khoản đang hoạt động (không bị khóa) mới nhận.
- **Giáo viên** chỉ gửi "theo lớp" cho lớp mình dạy; mọi phạm vi khác trả 403.
- Mỗi thông báo cũng là một dòng trong chuông thông báo (`ANNOUNCEMENT`). Đọc ở chuông hay ở mục "Thông báo chung" đều tính là đã đọc. "Xác nhận đã đọc" cũng tính là đã đọc.
- **Hẹn giờ:** job chạy mỗi phút (`app.announcements.send-cron`). Thông báo hẹn giờ hủy được trước khi gửi; đã gửi thì không thu hồi.
- **Tin nhắn (BR-15):**
  - Mỗi cặp gia đình – giáo viên (hoặc Admin) có một cuộc trò chuyện. Giáo viên "đang dạy con" là giáo viên của lớp chưa đóng mà con đang học (dạy thay không tính).
  - Kiểm tra lại ở mỗi tin nhắn: khi giáo viên thôi dạy thì vẫn đọc được lịch sử nhưng không gửi thêm.
  - Giáo viên không nhắn cho nhau hay cho Admin; gia đình không nhắn cho nhau.
  - Không dùng kết nối thời gian thực: màn tin nhắn tự tải lại mỗi 5 giây. Tin nhắn không tạo thông báo trong chuông và không gửi email.
- **Email** gửi sau khi lưu xong dữ liệu, chạy nền; lỗi gửi email chỉ ghi log, không làm hỏng thao tác chính. Gửi cho mọi tài khoản có địa chỉ email, cho mọi loại thông báo trong chuông.
- **Cảnh báo học phí sắp đến hạn** (`PAYMENT_DUE_SOON`): mỗi phiếu báo một lần khi còn 3 ngày (cấu hình được, 0 là tắt), chạy cùng job 7h30 với quá hạn.
- **Cấu hình (AD-13)** lưu ở bảng `app_settings`; giá trị trong `application.yaml` chỉ còn là mặc định. Có 8 tham số: hạn báo nghỉ, số buổi bù tối đa, thời hạn sửa điểm danh, ngày lập phiếu thu, hạn đóng, nhắc trước hạn, ngưỡng điểm thấp, ngưỡng vắng nhiều. Mỗi lần đổi ghi nhật ký. Ngày lập phiếu từ 1 đến 28. **Job lập phiếu giờ chạy 2h sáng mỗi ngày** và chỉ lập vào ngày đã cấu hình.
- **Báo cáo mới:** sĩ số và chỗ trống (lớp chưa đóng); học sinh mới (lần đầu vào học ở trung tâm trong tháng) và nghỉ (lớp cuối cùng kết thúc trong tháng, không còn lớp nào; chuyển lớp không tính).
- **Xuất Excel** (Apache POI, chỉ Admin): sĩ số lớp, học sinh mới / nghỉ, chuyên cần, doanh thu, công nợ, số buổi dạy. Mỗi file dùng đúng hàm tính của màn hình tương ứng.
- **Sao lưu:** đường dẫn mysqldump ở `app.backup.mysqldump` (máy này dùng bản đi kèm MySQL Workbench). Mật khẩu CSDL truyền qua biến môi trường, không nằm trên dòng lệnh. Chỉ tải được tệp tên `backup-yyyyMMdd-HHmmss.sql` trong thư mục sao lưu.

### API gateway (thêm ngoài spec, người dùng yêu cầu ngày 2026-12-21; chi tiết kỹ thuật ở `CLAUDE.md`)

Người dùng yêu cầu tạo service API-GATEWAY, tự chọn các chức năng cơ bản, và client giờ gọi qua service này. Tôi tự quyết các điểm dưới (chưa hỏi người dùng; hãy xem lại):

- **Công nghệ:** Spring Cloud Gateway (cùng hệ Spring Boot 3.3.5), dự án Maven riêng ở `api-gateway/`, cổng **8888**. Spring Cloud 2023.0.3 (bản 2023.0.4 lỗi khi chạy với Boot 3.3.5).
- **Đường dẫn:** client gọi `/api/v1/identity/**`, gateway bỏ `/api/v1` rồi chuyển tới backend `/identity/**`. Service sau này thêm route `/api/v1/<tên>/**`. Backend vẫn nghe ở 8080 (dev, test); khi triển khai chỉ mở cổng gateway.
- **Kiểm tra token ở cổng:** mọi request (trừ đăng nhập, verify, đăng xuất, refresh và preflight CORS) phải có Bearer token được `/auth/verify` của backend chấp nhận, nếu không trả 401 mã 1007 (giống backend). Backend vẫn tự kiểm tra đầy đủ như cũ (vai trò, khóa, đổi mật khẩu, phạm vi dữ liệu). Mỗi request vì vậy có thêm một lần gọi verify; không cache để token đã đăng xuất bị chặn ngay.
- **Giới hạn tần suất** theo IP, lưu trong bộ nhớ: đăng nhập 20 lần/phút, các API khác 300 lần/phút; vượt thì 429 mã 2001. Nhiều máy dùng chung một IP (mạng của trung tâm) thì dùng chung hạn mức, nên đặt rộng; đổi ở `app.gateway.rate-limit`.
- **CORS** đặt ở gateway (mặc định cho `http://localhost:5173`, đổi bằng `CORS_ALLOWED_ORIGINS`). Dev vẫn đi qua proxy của Vite nên không cần CORS.
- **Mã request và log truy cập:** mỗi request có `X-Request-Id`; gateway ghi một dòng log (phương thức, đường dẫn, mã trạng thái, thời gian, IP).
- **IP thật cho nhật ký:** gateway bỏ header `X-Forwarded-For` do client tự gửi và gửi IP thật; backend bật `server.forward-headers-strategy: native` để `AuditLog.ip` là IP client chứ không phải IP gateway. Đặt sau nginx thì sửa `app.gateway.trusted-proxies`.
- **Lỗi của gateway** cùng dạng `ApiResponse`, mã riêng từ 2001: 2001 quá nhiều request, 2002 service không chạy, 2003 service trả lời quá lâu (quá 120 giây), 2004 không có API. Frontend có câu tiếng Việt cho các mã này.
- **Chưa làm** (có thể thêm sau): circuit breaker, cân bằng tải và service discovery (mới có một service), giới hạn tần suất dùng chung qua Redis khi chạy nhiều gateway, HTTPS (vẫn để reverse proxy lo).
- **Sửa kèm ở backend:** `/auth/verify` trước đây trả 500 khi token không phải JWT (ví dụ `abc`); nay trả `valid: false`, nên gateway trả 401 thay vì 503.
- **Cấu trúc thư mục (người dùng chốt ngày 2026-12-21):** mỗi service một thư mục riêng, đủ `pom.xml`, `mvnw`, `src`: `identity-service/` (chuyển từ gốc repo vào, giữ lịch sử git) và `api-gateway/`. `pom.xml` ở gốc chỉ để gom 2 module, nên mở repo trong IntelliJ là thấy đủ 2 module. Gốc repo được dọn gọn (người dùng yêu cầu cùng ngày): không còn Maven wrapper ở gốc (chạy Maven trong thư mục từng service), đặc tả chuyển vào `docs/spec/`, tài liệu cũ vào `docs/legacy/`, `mySql/docker-compose.yml` thành `identity-service/docker-compose.yml`.
- **Đã chạy thử thật (2026-12-21):** đăng nhập `admin` qua gateway, gọi `/me` có token (200), không token (401 mã 1007), đăng xuất rồi gọi lại (401), `/actuator/health` (UP).

### Chống DDoS (thêm ngoài spec, người dùng yêu cầu ngày 2026-12-24)

Người dùng yêu cầu tự nghiên cứu và chọn chỗ đặt (trước hay sau gateway). Tôi tự quyết các điểm dưới (hãy xem lại):

- **Đặt hai lớp, không tạo service mới.** Lớp chính ở **trước gateway** (CDN / dịch vụ chống DDoS như Cloudflare), vì tấn công làm nghẽn băng thông phải bị chặn trước khi tới máy chủ. Lớp hai ở **trong gateway**, chặn trước khi request xuống các service. Không đặt sau gateway.
- ✅ **Đã làm trong gateway** (`app.gateway.flood.*`): tối đa 2000 kết nối (200 mỗi IP); gửi header quá 30 giây hoặc gửi body quá chậm thì ngắt; tối đa 150 request xử lý cùng lúc (50 mỗi IP, 40 cho các API công khai như đăng nhập); body tối đa 1 MB; bộ đếm theo IP có trần. Mã lỗi mới 2005 (quá tải), 2006 (dữ liệu quá lớn). Các con số do tôi ước lượng, chưa thử tải.
- ❌ **Chưa làm, cần khi triển khai:** đưa tên miền qua CDN; chỉ cho CDN gọi vào máy chủ; đóng cổng 8080, 8090 và 3306 với bên ngoài (hai service đang nghe trên mọi địa chỉ mạng, gọi thẳng vào là bỏ qua gateway); đặt `trusted-proxies` đúng số proxy.
- Không tự khóa IP tạm thời: nhiều người trong trung tâm dùng chung một IP, khóa nhầm là cả trung tâm mất kết nối.

### Log service (thêm ngoài spec, người dùng yêu cầu ngày 2026-12-21; chi tiết kỹ thuật ở `log-service/TECHNICAL.md`)

Người dùng yêu cầu: ghi lại mọi câu SQL khi hệ thống chạy, viết SQL cho đẹp và ghi `--[tên tham số]` cạnh chỗ truyền tham số; màn tìm kiếm có bộ lọc theo module, tên API và các chi tiết (càng chi tiết càng chính xác); tự nghiên cứu cách đặt tên API và áp dụng cho tìm kiếm; ghi tài liệu kỹ thuật trong `log-service`. Tôi tự quyết các điểm dưới (chưa hỏi người dùng; hãy xem lại):

- **Kiến trúc:** service riêng `log-service/` (cổng 8090, CSDL MySQL riêng `log_service`). identity-service bắt mọi câu ở tầng JDBC (thư viện datasource-proxy) rồi gửi theo lô mỗi giây; log-service định dạng và lưu. log-service chưa chạy thì identity vẫn chạy bình thường, các câu trong lúc đó bị bỏ (có cảnh báo trong log).
- **"Module"** = tên service (`identity-service`). Nhóm chức năng trong một service thì tìm theo tiền tố tên API.
- **Quy ước tên API** (theo Google AIP-121/131–136/190 và `operationId` của OpenAPI): `khu-vực.tài-nguyên[.tài-nguyên-con].hành-động`, ví dụ `admin.classes.list`, `admin.classes.close`, `teacher.sessions.attendance.update`, `auth.login`. Tên tự sinh từ method và mẫu đường dẫn, không phải khai báo tay; 183 endpoint hiện có không trùng tên. Câu chạy ngoài request: `job.<lớp>.<hàm>`, `startup.…`, `background.…`. Tìm theo tiền tố trọn từng phần: `admin` → `admin.classes` → `admin.classes.close`.
- **Tên tham số** = tên cột suy ra từ SQL (cột được so sánh, được INSERT hay SET; `limit`/`offset`; không suy ra được thì `param1`…), vì Hibernate không giữ tên tham số JPQL khi xuống JDBC.
- **SQL đẹp** thay `?` bằng giá trị thật (dạng literal MySQL, dán vào Workbench chạy được) và ghi `--[tên]` cuối dòng; vẫn lưu SQL gốc có `?` và bảng tham số.
- **Bảo mật:** chỉ ADMIN xem (log-service hỏi identity `/me`); tham số `password_hash`, `password`, `secret` lưu thành `***`; gateway chặn `/api/v1/*/internal/**` (404) nên không gửi log giả từ ngoài vào được; key ghi `LOG_INGEST_KEY` phải đổi khi triển khai.
- **Lưu 3 ngày** (`app.retention.days`), job chạy mỗi giờ một lần, xóa các câu cũ hơn 3 ngày (người dùng chốt ngày 2026-12-22; trước đó là 7 ngày, xóa lúc 3h30). Mỗi request kèm thêm câu `auth.verify` do gateway gọi, nên dữ liệu tăng khá nhanh.
- **Màn hình:** Hệ thống → **Nhật ký truy vấn** (`/admin/query-logs`). Bấm tên API, người dùng, bảng hoặc request ID trong kết quả để lọc theo giá trị đó; mở một dòng để xem SQL đẹp, chép SQL, xem SQL gốc và bảng tham số.
- **Đã chạy thử thật (2026-12-21)** với MySQL: đăng nhập, `/me`, danh sách lớp, tìm học sinh, nhật ký hệ thống, đều được ghi với đúng tên API, người dùng, request ID; câu UPDATE khi đăng nhập che `password_hash`; tìm qua gateway mới hoạt động, `/internal/**` bị chặn 404.
- **Chỉnh theo góp ý của người dùng (2026-12-22):**
  - Log không ghi các câu do chính việc xem log sinh ra (gateway kiểm tra token và log-service hỏi `/me`): header nội bộ `X-Query-Log: off`.
  - SQL hiển thị dùng tên bảng thật thay cho alias `u1_0` của Hibernate; vẫn xem được câu Hibernate gửi đi. Tôi hiểu "query gốc" theo nghĩa này; chưa làm việc hiện câu JPQL viết trong code.
  - Sửa cột API bị bóp hẹp ở màn Nhật ký truy vấn.
- **Gom log theo thao tác (người dùng yêu cầu ngày 2026-12-22):** mỗi "session" là một bản ghi, và chỉ lưu câu SQL của thao tác người dùng (tìm kiếm, xem, lưu…). Tôi hiểu "session" là **một lần gọi API**, không phải một phiên đăng nhập. Không còn ghi job, câu lúc khởi động, câu kiểm tra token và lời gọi giao diện tự chạy (`app.query-log.ignored-apis`). Bảng mới `request_logs`; bảng cũ `query_logs` đã xóa ngày 2026-12-22 theo yêu cầu của người dùng. Thay cho các mô tả "ghi mọi câu", tên `job.…`/`startup.…` ở trên.
- **Lưu log ra file `.txt` thay cho MySQL (người dùng yêu cầu ngày 2026-12-24, vì log làm phồng CSDL):** file nằm ở `log-service/logs/queries-<ngày>-<số>.txt`, đọc được bằng Notepad. Màn Nhật ký truy vấn giữ nguyên, đọc thẳng từ file. Thay cho các mô tả lưu bằng MySQL ở trên. Tôi tự quyết (hãy xem lại):
  - Tối đa 200 MB tổng cộng (khoảng 70.000 thao tác), 10 MB mỗi file; vượt thì xóa file cũ nhất. Vẫn giữ 3 ngày, nhưng xóa theo cả file.
  - Thư mục `logs/` không đưa vào Git, vì log có dữ liệu cá nhân.
  - Log cũ trong MySQL không chuyển sang. Database `log_service` không còn dùng, người dùng đồng ý xóa (2026-12-24). Máy có MySQL chạy trong Docker không có database này; **còn phải xóa trên máy phát triển kia** (`DROP DATABASE log_service;`).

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
  - `vite.config.ts` đọc biến `BACKEND_URL` để đổi địa chỉ backend mà proxy trỏ tới (từ 2026-12-21 đổi thành `GATEWAY_URL`: proxy `/api` tới API gateway).
- **Kết quả các tiêu chí nghiệm thu** (`Phase2AcceptanceTest`, mỗi tiêu chí một lớp `@Nested`):
  1. ✅ Tạo được lớp học T2, T4, T6 lúc 18:00–19:30. Lớp thứ hai trùng phòng bị từ chối (mã 1031), trùng giáo viên bị từ chối (mã 1030).
  2. ✅ Ghi danh vào lớp đã đủ sĩ số hoặc bị trùng giờ đều bị từ chối, kèm thông báo nêu rõ lớp và giờ.
  3. ✅ Chuyển lớp giữ ghi danh cũ (LEFT, có `leftAt`) và tạo ghi danh mới (có `transferredFromId`).
  4. ✅ Giáo viên A gọi API lớp hoặc học sinh của giáo viên B thì nhận 403.
  5. ✅ Tài khoản gia đình gắn 2 học sinh thấy cả hai, còn học sinh khác thì nhận 403.
  6. ✅ Mọi thay đổi đều ghi `AuditLog` với giá trị cũ và mới. Thao tác bị từ chối thì không ghi dòng nào.
- **Chạy thử trên MySQL:** đã tạo dữ liệu mẫu qua API, mọi lệnh đúng như mong đợi. Dữ liệu mẫu gồm 2 môn, 2 cấp độ, 2 phòng, 2 giáo viên, 2 lớp, 2 học sinh và tài khoản gia đình `0912345001`. Mật khẩu tạm của giáo viên và gia đình chưa đổi; Admin đặt lại mật khẩu nếu cần đăng nhập thử.

## Giai đoạn 3: đã làm gì

- **Backend:** entity `Session` (bảng `sessions`), `Attendance`, `AbsenceNotice`, `Notification`; cột mới `Enrollment.heldAt`. `SessionGenerator` (sinh buổi, đồng bộ khi sửa hay đóng lớp) và `SessionJobs` (job đêm và lúc khởi động), `Rosters` (danh sách một buổi), `SessionRules` (BR-04 cho từng buổi), `SessionService`, `AbsenceService`, `NotificationService`, `ReportService`. Cấu hình ở `app.sessions.*`. Mã lỗi mới từ 1051 đến 1064.
- **API:**
  - `/admin/sessions` (kèm `/generate`, `/{id}/cancel|reschedule|substitute|attendance|close`), `POST /admin/classes/{id}/sessions` (buổi bù)
  - `/admin/absence-notices` (kèm `/{id}/makeup-options`, `PUT|DELETE /{id}/makeup`)
  - `/admin/reports/attendance`, `/admin/reports/teaching?month=`
  - `/teacher/sessions`, `/teacher/sessions/{id}` (kèm `/attendance`, `/close`)
  - `/family/students/{id}/sessions|attendance|absences`, `/family/absences/{id}/cancel`
  - `/me/notifications` (kèm `/unread-count`, `/{id}/read`, `/read-all`)
- **Frontend:**
  - Admin: Buổi học (lịch tuần thật, sinh buổi), chi tiết buổi (dời, dạy thay, hủy, điểm danh, ghi nội dung), Báo nghỉ & học bù, Báo cáo; nút "Thêm buổi bù" ở chi tiết lớp.
  - Giáo viên: Lịch dạy (hôm nay và theo tuần), màn điểm danh cho điện thoại: mọi học sinh mặc định "Có", bấm một lần để đổi, một nút Lưu cho cả lớp.
  - Gia đình: Lịch học & báo nghỉ (chọn nhiều buổi rồi báo một lần), Điểm danh theo tháng kèm danh sách báo nghỉ và buổi bù.
  - Chuông thông báo và trang Thông báo cho mọi vai trò.
  - Sửa lỗi có từ giai đoạn 2: `npm run build` hỏng vì `vite.config.ts` dùng `process` mà không có kiểu Node.
- **Kết quả các tiêu chí nghiệm thu** (`Phase3AcceptanceTest`):
  1. ✅ Lớp T2–T4–T6: tạo lớp sinh đúng 12 buổi trong 4 tuần; sinh cho khoảng 01–14/03 tạo đúng 6 buổi, chạy lại (kể cả sau khi dời một buổi) tạo 0 buổi, mở rộng khoảng chỉ tạo buổi còn thiếu và dừng ở ngày kết thúc lớp.
  2. ✅ Báo nghỉ sau giờ bắt đầu bị từ chối (1056), hủy báo nghỉ sau giờ bắt đầu cũng vậy; báo nghỉ hợp lệ hiện sẵn "Vắng có báo" kèm lý do trên màn điểm danh.
  3. ⚠️ Điểm danh 20 học sinh: một màn hình, một lần lưu (test lưu 20 học sinh bằng một request). **Thời gian dưới 1 phút trên điện thoại cần thử tay.**
  4. ✅ Giáo viên khác nhận 403; giáo viên dạy thay điểm danh được còn giáo viên lớp thì không; sau 24 giờ kể từ giờ kết thúc giáo viên nhận 1054, Admin vẫn sửa được; mọi thay đổi ghi nhật ký.
  5. ✅ Vắng không báo tạo đúng một cảnh báo cho mỗi tài khoản gia đình gắn với học sinh (2 tài khoản), không gửi cho gia đình khác, không gửi lặp khi lưu lại.
  6. ✅ Buổi bù thứ 3 trong tháng cho cùng lớp bị từ chối (1059), buổi bù của tháng khác vẫn được; buổi hết chỗ bị từ chối (1060); có mặt rồi thì không xếp bù (1061).
  7. ✅ Báo cáo số buổi dạy khớp số buổi DONE, buổi dạy thay tính cho người dạy thay, buổi hủy và buổi chưa đóng không tính.
- **Chạy thử trên MySQL:** khởi động sinh 14 buổi cho 2 lớp mẫu (Toán 9: 12 buổi; Lý 9 bắt đầu 04/01: 2 buổi).

## Giai đoạn 4: đã làm gì

- **Backend:** entity `FeePlan`, `Invoice`, `InvoiceLine`, `Payment`, `EnrollmentHold`; cột mới `Enrollment.discountReason`, `Enrollment.billableFrom`, `Notification.invoiceId`. `FeeCalculator` và `Billing` (hàm thuần tính tiền), `InvoiceGenerator` (lập phiếu nháp), `FeePlanService`, `InvoiceService`, `InvoiceOverdueTask`, `InvoiceJobs`, `FamilyFeeService`. Cấu hình ở `app.fees.*`. Mã lỗi mới từ 1065 đến 1075.
- **API:**
  - `/admin/classes/{id}/fee-plans`
  - `/admin/invoices` (kèm `/generate`, `/issue-all`, `/{id}/issue|void|lines|payments`), `/admin/payments/{id}`
  - `/admin/debts`, `/admin/debts/remind`, `/admin/reports/revenue?month=`
  - `/family/students/{id}/invoices|payments`, `/family/invoices/{id}`
- **Frontend:**
  - Admin: mức học phí ở chi tiết lớp; Phiếu thu (lập, lọc, phát hành tất cả); chi tiết phiếu (phát hành, thu tiền, thêm điều chỉnh, hủy); biên lai in được; Công nợ (tổng, lọc theo tháng và lớp, nhắc); tab Doanh thu ở Báo cáo; lý do giảm giá khi ghi danh và khi sửa giảm giá.
  - Gia đình: trang Học phí (phiếu theo tháng, chi tiết từng dòng, thông tin chuyển khoản có nút sao chép, lịch sử đóng tiền). Bấm thông báo học phí thì mở trang này.
- **Kết quả các tiêu chí nghiệm thu** (`Phase4AcceptanceTest`, `FeeCalculatorTest`; từ 2026-12-24 nằm ở `finance-service`):
  1. ✅ Học sinh học 2 lớp có đúng 1 phiếu một tháng với 2 dòng; lập lại thì cập nhật phiếu nháp, không tạo phiếu thứ hai; phiếu đã phát hành thì bỏ qua.
  2. ✅ Buổi hủy không bù trước khi lập phiếu thì không tính (12/13 → 1.108.000 đ); hủy sau khi phát hành thì tháng sau có dòng điều chỉnh −92.000 đ; buổi bù cả lớp vẫn tính; học sinh vắng vẫn tính.
  3. ✅ Vào lớp giữa tháng (theo tháng) tính theo tỉ lệ (8/13 → 738.000 đ); học thử không tính; chuyển chính thức giữa tháng thì tháng sau tính bù 7/13; bảo lưu và nghỉ học dừng tính phí.
  4. ✅ Đóng một phần thì phiếu thành PARTIAL; quá hạn thì OVERDUE và nhắc một lần; số còn lại thành "Nợ kỳ trước" của phiếu sau, phiếu cũ bị khóa (1071); công nợ không tính trùng.
  5. ✅ Không có API xóa phiếu; hủy phiếu đã có thanh toán bị từ chối (1070); dòng điều chỉnh cần lý do và ghi nhật ký (giá trị cũ và mới).
  6. ✅ Giáo viên nhận 403 ở mọi API học phí; gia đình chỉ thấy phiếu đã phát hành của con mình, phiếu của học sinh khác (hay mã không tồn tại) trả 403.
  7. ✅ Công thức giảm giá, tỉ lệ, nợ cũ (cả nợ âm), làm tròn đến 1.000 đ.
- **Chạy thử trên MySQL:** khởi động điền `billableFrom` cho 2 ghi danh cũ; lập phiếu tháng 01/2027 báo đúng lớp chưa có mức phí.

## Giai đoạn 5: đã làm gì

- **Backend:** entity `Comment` (bảng `comments`), `Homework`, `HomeworkResult`, `ClassTest` (bảng `class_tests`, là "Test" của spec), `TestScore`. `LearningAccess` (quyền và danh sách học sinh), `CommentService`, `HomeworkService`, `ClassTestService`, `LearningStatsService`, `FamilyLearningService`. Cấu hình ở `app.learning.*`. Mã lỗi mới từ 1076 đến 1085. Thông báo mới: `TEST_PUBLISHED`, `SCORE_CHANGED`, `LOW_SCORE`, `HOMEWORK_MISSED`.
- **API:**
  - Giáo viên: `/teacher/sessions/{id}/comments`, `/teacher/classes/{id}/monthly-comments?month=`, `/teacher/classes/{id}/homework|tests|stats`, `/teacher/homework/{id}` (kèm `/results`), `/teacher/tests/{id}` (kèm `/scores`, `/publish`)
  - Admin (chỉ GET): `/admin/sessions/{id}/comments`, `/admin/classes/{id}/monthly-comments|homework|tests`, `/admin/homework/{id}`, `/admin/tests/{id}`, `/admin/students/{id}/comments|scores`
  - Gia đình: `/family/students/{id}/comments|homework|scores|journal?month=`
- **Frontend:**
  - Giáo viên: nhận xét sau buổi ngay trong màn điểm danh (bấm câu mẫu rồi ghi thêm); trang lớp có các tab Học sinh, Bài tập, Kiểm tra, Nhận xét tháng, Thống kê; màn chấm bài tập và màn nhập điểm cả lớp (lưu nháp, công bố).
  - Gia đình: trang Kết quả học tập (Điểm & tiến bộ có biểu đồ theo lớp, Nhận xét, Nhật ký buổi học) và trang Bài tập. Bấm thông báo điểm hay bài tập thì mở đúng trang.
  - Admin: thẻ "Học tập (chỉ xem)" ở chi tiết lớp và chi tiết học sinh; nhận xét sau buổi ở chi tiết buổi.
- **Kết quả các tiêu chí nghiệm thu** (`Phase5AcceptanceTest`, `progress.test.ts`):
  1. ✅ Điểm nháp không có ở tài khoản gia đình (không điểm, không thông báo); sau khi công bố thì có, kèm thông báo, và cảnh báo điểm thấp cho học sinh dưới 50%.
  2. ✅ Gia đình học sinh A nhận 403 khi đọc điểm, nhận xét, bài tập, nhật ký của học sinh B; chỉ thấy dữ liệu của con mình. Học sinh đã nghỉ lớp vẫn xem được điểm và nhận xét cũ.
  3. ✅ Giáo viên không tạo được bài tập, bài kiểm tra, nhận xét tháng cho lớp mình không dạy (403), không nhập điểm, công bố hay chấm bài của lớp khác. Giáo viên dạy thay ghi được nhận xét cho buổi mình dạy, còn giáo viên của lớp thì không ghi cho buổi đó.
  4. ✅ Sửa điểm đã công bố tạo dòng nhật ký (giá trị cũ, giá trị mới, người sửa) và thông báo "Điểm đã được sửa" cho gia đình học sinh đó; sửa xuống dưới ngưỡng thì có thêm cảnh báo; sửa điểm nháp không báo ai.
  5. ✅ API trả điểm theo thứ tự ngày kiểm tra dù nhập không theo thứ tự; hàm dựng biểu đồ (`progressSeries`) cũng xếp theo ngày (test frontend).
- **Chạy thử trên MySQL:** khởi động tạo các bảng mới; API học tập của lớp mẫu trả về đúng (chưa có dữ liệu).

## Giai đoạn 6: đã làm gì

- **Backend:**
  - Entity: `Announcement`, `AnnouncementRecipient`, `Conversation`, `Message`, `AppSetting`; cột mới `Notification.announcementId`, `Invoice.dueSoonAt`.
  - Service: `AnnouncementService` (+ `AnnouncementJobs`), `MessageService`, `SettingsService`, `ExcelExportService`, `BackupService` (+ `BackupJobs`), `NotificationMailer` / `SmtpMailGateway` (email). `ReportService` có thêm báo cáo sĩ số và học sinh mới / nghỉ.
  - Cấu hình: `app.mail.*`, `app.backup.*`, `app.announcements.*`, `app.fees.invoice-day` và `reminder-days`.
  - Thư viện mới: `spring-boot-starter-mail`, `poi-ooxml`. Mã lỗi mới từ 1086 đến 1094.
- **API:**
  - `/admin/announcements` và `/teacher/announcements` (kèm `/{id}`, `/{id}/cancel`); `/me/announcements` (kèm `/{id}/read`, `/{id}/ack`)
  - `/me/contacts`, `/me/conversations` (kèm `/unread-count`, `/{id}/messages`)
  - `/admin/settings`, `/admin/backups` (kèm `/{name}` để tải)
  - `/admin/reports/classes`, `/admin/reports/students?month=`, `/admin/reports/{type}/export`
- **Frontend:**
  - Admin: Gửi thông báo (soạn, hẹn giờ, xem tỉ lệ đã đọc và từng người nhận); Báo cáo có thêm các tab Sĩ số lớp, Học sinh mới / nghỉ, Công nợ, và nút Xuất Excel ở mọi tab; Cấu hình; Sao lưu.
  - Giáo viên: Thông báo lớp.
  - Mọi vai trò: Trung tâm thông báo (tab "Cảnh báo & nhắc nhở" và tab "Thông báo chung" có nút xác nhận); Tin nhắn (danh sách bên trái, khung chat bên phải; trên điện thoại hiện từng phần).
- **Kết quả các tiêu chí nghiệm thu** (`Phase6AcceptanceTest`, `NotificationMailerTest`, `BackupServiceTest`):
  1. ✅ Thông báo theo lớp chỉ đến gia đình có con đang học lớp đó (học sinh đã nghỉ và lớp khác không nhận); "còn nợ" chỉ đến gia đình còn nợ, kể cả học sinh đã nghỉ; theo môn và toàn trung tâm (gia đình / giáo viên / cả hai) đúng người. Giáo viên chỉ gửi được cho lớp mình (403 với lớp khác, "còn nợ", toàn trung tâm).
  2. ✅ Thông báo hẹn giờ không gửi lúc 9:59, gửi đúng 10:00 và chỉ một lần; thống kê đã đọc / đã xác nhận đúng sau từng thao tác (đọc hai lần tính một, đọc ở chuông cũng tính); hủy trước giờ thì không gửi.
  3. ✅ Gia đình nhận 403 (mã 1090) khi nhắn cho giáo viên không dạy con mình; giáo viên cũng không mở được trò chuyện với gia đình lớp khác; người ngoài không đọc được cuộc trò chuyện; khi học sinh nghỉ lớp thì không gửi thêm được, lịch sử vẫn còn.
  4. ✅ Trung tâm thông báo của một gia đình có đủ: phiếu thu, vắng không báo, điểm thấp, bài tập chưa làm, sắp đến hạn học phí (một lần), quá hạn học phí.
  5. ✅ Doanh thu và công nợ khớp số liệu phiếu và thanh toán của giai đoạn 4; file Excel mở được bằng POI và số trong file khớp màn hình; giáo viên nhận 403 khi xuất.
  6. ✅ Đổi thời hạn sửa điểm danh (24 → 48 giờ) và hạn đóng học phí (10 → 5 ngày) có hiệu lực ngay, về mặc định cũng vậy; giá trị ngoài khoảng bị từ chối (1086) và không đổi gì; mọi thay đổi ghi nhật ký.
  - Email: chỉ gửi khi bật, nội dung giống thông báo trong web, lỗi SMTP không làm hỏng thao tác (test đơn vị).
- **Chạy thử trên MySQL:** khởi động tạo các bảng mới; sao lưu thật bằng mysqldump ra tệp 73 KB trong `backups/`; xuất Excel sĩ số lớp, báo cáo sĩ số và danh bạ tin nhắn trả về đúng.

## Chuẩn bị chạy thật (2026-12-23)

Người dùng yêu cầu sửa ba vấn đề nêu trong bản đánh giá backend, kèm tài liệu Word: `docs/Khac-phuc-3-van-de-backend.docx`.

- ✅ **Khóa bí mật** ra khỏi mã nguồn, đã thay khóa ký token. Máy phát triển dùng `local-secrets.properties` (không có trong Git).
- ✅ **Thao tác đồng thời:** khóa dòng, `@Version`, mã lỗi 1104. Thử trên MySQL: tắt khóa thì 9/10 test hỏng, có khóa thì đạt 10/10.
- ✅ **Flyway** cho cả hai service (từ 2026-12-24 chỉ còn identity-service; log-service không dùng CSDL nữa). Database local đã lên phiên bản 2, dữ liệu giữ nguyên; bản sao lưu trước khi sửa: `identity-service/backups/before-flyway-2026-12-23-*.sql`.
- Tôi tự quyết: dùng chung `DB_USERNAME`/`DB_PASSWORD` cho hai service; chờ khóa tối đa 10 giây; bỏ ba lớp vá dữ liệu lúc khởi động (database cũ hơn 2026-12-23 phải chạy bản mã nguồn trước đó một lần).
- Chưa làm: việc trên server (khóa riêng, tài khoản MySQL riêng), mã phiếu/biên lai/học sinh vượt 99.999, thử tải.
- Máy dùng MySQL trong Docker (2026-12-24): đã tạo `local-secrets.properties`, sao lưu (`backups/before-flyway-2026-12-24-211803.sql`) rồi lên Flyway phiên bản 2. Theo yêu cầu người dùng, tác vụ Windows "Docker image prune" xóa image rác (không tên, không dùng) mỗi 4 giờ; không đụng container và volume.

## Chuẩn bị deploy lên live (2026-12-24)

Người dùng yêu cầu chuẩn bị sẵn mọi thứ, chưa có VPS hay CI/CD. Hướng dẫn đầy đủ: **`docs/DEPLOY.md`**. Tôi tự quyết các điểm dưới (hãy xem lại):

- Một máy chủ Linux, Docker Compose, Caddy (tự có HTTPS), MySQL 8.4; GitHub Actions để test và đóng gói, deploy chỉ khi bấm tay.
- ✅ Đã chạy thử bản đóng gói với cấu hình live ngoài container. ❌ Chưa thử image Docker, MySQL 8.4, HTTPS thật, email thật (máy này không có Docker; CI sẽ thử hai mục đầu khi push).
- Sửa một lỗi chặn: backend ghi cứng CORS `localhost:5173`, lên tên miền thật là không đăng nhập được.
- **Người dùng cần làm:** cân nhắc chuyển repo GitHub sang riêng tư (đang công khai, file này có mật khẩu admin chạy thử); mua VPS (4 GB RAM) và tên miền; chọn nơi lưu bản sao lưu ngoài máy chủ; tìm hiểu luật về dữ liệu trẻ em.

## Tách service báo cáo và tài chính (người dùng yêu cầu ngày 2026-12-24, kế hoạch đã duyệt, nhánh `split-services`)

| Bước | Trạng thái |
| --- | --- |
| 1. `report-service` (cổng 8091, không có database) | ✅ Xong 2026-12-24. 9 test mới; 5 báo cáo giống hệt bản cũ trên dữ liệu máy này (dữ liệu ít: 1 lớp, chưa có phiếu thu) |
| 2. `finance-service` (cổng 8092, database riêng `finance_service`) | ✅ Xong phần code 2026-12-24. Đã chuyển mức phí, phiếu thu, thanh toán, công nợ, nhắc nợ, trang Học phí của gia đình. Lớp, buổi học, bảo lưu, cấu hình, thông báo, nhật ký vẫn ở identity-service. **Chưa chuyển dữ liệu thật trên máy người dùng** (cách làm ở dưới) |
| 3. Thanh toán | Chưa làm. MoMo, Vietcombank (VietQR), màn "Chờ đối chiếu" |

Quyết định:

- **Database riêng** cho finance-service (người dùng chọn).
- **Vietcombank:** tài khoản cá nhân. Web tự tạo mã VietQR cho từng phiếu (có sẵn số tiền và nội dung) thay cho ảnh QR upload. Phiếu tự chuyển "đã đóng" nhờ một dịch vụ theo dõi tài khoản gọi vào web (Casso hoặc SePay; người dùng chưa chọn, cần hỏi phí và điều kiện); khi chưa có thì Admin xác nhận tay. Sai nội dung hoặc thừa tiền → "Chờ đối chiếu"; thiếu tiền → đóng một phần.
- **MoMo:** người dùng chưa trả lời có tài khoản MoMo Business hay chưa; làm với môi trường thử (sandbox). Chỉ ghi đã đóng khi MoMo xác nhận về server với chữ ký đúng.
- Một giao dịch báo nhiều lần chỉ được ghi một lần.
- MoMo, Casso, SePay cần gọi được vào web qua HTTPS công khai nên chỉ tự động sau khi deploy.
- Máy phát triển còn lại cần thêm dòng `INTERNAL_API_KEY=` (từ 32 ký tự) vào `local-secrets.properties`.

### Bước 2: kiểm tra và cách nâng cấp

Đã kiểm tra trên MySQL 8.0 tạm với dữ liệu mẫu (16 lớp, 140 lượt ghi danh; có giảm giá, hủy buổi, bảo lưu, nghỉ học, đóng một phần):

- Tạo và phát hành 60 phiếu tháng 12 bằng bản cũ (`6da97d5`), rồi lên bản mới: 60 phiếu, 130 dòng, 60 lần đóng (122.348.000 đ) giống hệt; công nợ và doanh thu giống hệt.
- Lập và phát hành tháng 1 bằng **cả hai bản** trên cùng dữ liệu: 60 phiếu giống hệt, kể cả bù trừ tháng trước và nợ mang sang.
- Tắt finance-service: các phần khác vẫn chạy, màn học phí báo lỗi. Mở trên trình duyệt: Phiếu thu, chi tiết, Công nợ, trang lớp, Học phí của gia đình không có lỗi.
- Chưa thử: image Docker và MySQL 8.4 (CI sẽ thử khi chạy).

**Nâng cấp máy đang có dữ liệu:**

1. Tắt mọi server, nhất là identity-service bản cũ (phiếu thu ghi vào bảng cũ sau khi chép sẽ bị bỏ sót).
2. Sao lưu: `mysqldump -u <tài khoản> -p --single-transaction --routines --triggers --result-file=truoc-khi-tach-finance.sql identity_service`.
3. Lấy mã mới. Kiểm tra `local-secrets.properties` có `INTERNAL_API_KEY` (từ 32 ký tự). Tài khoản `DB_USERNAME` phải được tạo database; nếu không, tạo sẵn `finance_service` và cấp quyền.
4. Chạy identity-service, chờ xong, rồi chạy finance-service. Log phải có 5 dòng `Old fee data copied and checked`; kết quả nằm ở bảng `finance_service.legacy_import`. Lệch số liệu thì nó hoàn tác và không khởi động.
5. IntelliJ: *Reload All Maven Projects*, thêm run configuration cho `FinanceServiceApplication`.

Quay lại bản cũ: bảng cũ còn nguyên, nhưng phiếu và tiền đóng ghi sau khi nâng cấp chỉ có ở `finance_service`.

Tôi tự quyết ở bước 2 (hãy xem lại):

- finance-service chỉ lưu mã học sinh, lớp; tên luôn hỏi identity-service. Vì vậy **identity-service tắt thì màn học phí cũng không dùng được** (báo lỗi, không đổi dữ liệu).
- Nhật ký thay đổi và thông báo được lưu cùng lúc với khoản tiền rồi gửi sang identity-service, thường trong một giây; chưa gửi được thì gửi lại, không mất, không trùng.
- Job lập phiếu và nhắc nợ: identity-service đang tắt thì thử lại mỗi 10 phút trong 2 giờ.
- Thông báo cho gia đình còn nợ: finance-service tắt thì báo lỗi, không gửi; thông báo hẹn giờ thì chờ phút sau. Mỗi thông báo hẹn giờ gửi riêng, một cái lỗi không chặn cái khác.
- File sao lưu chứa cả hai database. **Khôi phục bằng `mysql -u root -p < file.sql`, không ghi tên database**; lệnh này ghi đè cả hai.
- Bảng học phí cũ trong `identity_service` giữ lại, không dùng nữa; xóa bằng một migration sau khi bạn đã yên tâm.

## Rà soát test theo 3 vai trò (2026-12-24)

Kết luận: **chưa đủ**. Luồng chính và các tiêu chí nghiệm thu đã có test; còn thiếu chức năng phụ và một số test phạm vi dữ liệu. Mới rà soát, **chưa viết thêm test**. Backend: 218 test, 208 đạt, 0 lỗi, 10 bỏ qua (cần MySQL); độ phủ khoảng 86% dòng, 71% nhánh (JaCoCo chạy tay, không có trong `pom.xml`).

API đã có test chạy thành công: Admin 82/109, giáo viên 20/30, gia đình 13/16, dùng chung 26/31.

1. **Phạm vi dữ liệu và quyền (làm trước).** Code các chỗ này đều đã có kiểm tra, chỉ thiếu test:
   - Gia đình: xem lịch học, điểm danh, danh sách báo nghỉ của học sinh khác; hủy báo nghỉ của gia đình khác.
   - Giáo viên: sửa, xóa bài tập và bài kiểm tra của giáo viên khác; sửa đăng ký giờ dạy của người khác.
   - Mọi vai trò: đánh dấu đã đọc thông báo của người khác.
   - Quét toàn bộ API `/admin/**` với giáo viên và gia đình (phải 403); hiện chỉ thử một phần.
2. **Chức năng chưa có test chạy thành công:**
   - Admin: xóa mức phí, xóa dòng điều chỉnh, nhắc nợ; học lại sau bảo lưu; danh sách, sửa, cho cộng tác lại giáo viên; lọc báo nghỉ; đóng buổi thay giáo viên; sao lưu và tải về.
   - Giáo viên: sửa, xóa bài tập và bài kiểm tra; xem lại nhận xét tháng; sửa, xóa đăng ký giờ dạy.
   - Gia đình: xem lịch học, danh sách báo nghỉ, lịch sử đóng tiền.
   - Các lớp hẹn giờ (`InvoiceJobs`, `BackupJobs`, `SessionJobs`, `AnnouncementJobs`).
3. **Giao diện:** 21 test frontend chỉ kiểm tra hàm nhỏ; chưa có test mở màn hình thật theo từng vai trò (cần công cụ như Playwright). Điểm danh 20 học sinh dưới 1 phút trên điện thoại vẫn cần thử tay.

## Chạy thử demo

- Cần có `local-secrets.properties` ở thư mục gốc (chép từ `local-secrets.example.properties` rồi điền).

- Chạy theo thứ tự: backend `cd identity-service && ./mvnw spring-boot:run` (cần MySQL, cổng 8080), log service `cd log-service && ./mvnw spring-boot:run` (cổng 8090, để có Nhật ký truy vấn), report service `cd report-service && ./mvnw spring-boot:run` (cổng 8091, báo cáo), finance service `cd finance-service && ./mvnw spring-boot:run` (cổng 8092, học phí; chạy sau backend), API gateway `cd api-gateway && ./mvnw spring-boot:run` (cổng 8888), rồi `cd frontend && npm run dev`, mở http://localhost:5173. Frontend gọi `/api/v1/identity/...` qua gateway; thiếu gateway thì mọi màn báo lỗi kết nối.
- Vite 8 chỉ cho chạy một dev server cho mỗi dự án. Muốn chạy song song với server đang chạy thì build rồi dùng `GATEWAY_URL=http://localhost:8889 npx vite preview --port 5174`, với một gateway thứ hai chạy kèm `-Dspring-boot.run.arguments=--server.port=8889` và biến môi trường `IDENTITY_SERVICE_URL` trỏ tới backend thứ hai (chạy kèm `-Dspring-boot.run.arguments=--server.port=8081`).
- Tài khoản: xem bảng **Tài khoản chạy thử** ở đầu file.

## Tồn đọng / lưu ý

- Chưa có import Excel (người dùng chọn để sau, 2026-12-12).
- MySQL local còn các bảng cũ `user`, `role`, `permission` và bảng nối của chúng, không còn dùng. Có thể xóa tay.
- `TEST_GUIDE.md`, `*_SUMMARY.md`, `COMPLETION_CHECKLIST.md`, `DOCUMENTATION_INDEX.md` (nay ở `docs/legacy/`) đã lỗi thời.
- Token chưa tự refresh ở frontend: hết hạn sau 1 giờ thì người dùng phải đăng nhập lại.
- HTTPS do Caddy đảm nhiệm khi triển khai (`deploy/Caddyfile`), chưa chạy trên tên miền thật.
- Danh sách điểm danh của buổi đã qua (giai đoạn 3) chỉ dựa vào `heldAt` hiện tại, nên học sinh đã bảo lưu rồi học lại vẫn hiện trong các buổi lúc đang bảo lưu. Tính học phí thì đã dùng lịch sử `enrollment_holds`.
- Biên lai in từ trình duyệt (chưa xuất PDF hay gửi email). Thanh toán trực tuyến, QR động, hóa đơn điện tử nằm ngoài phạm vi giai đoạn 4.
