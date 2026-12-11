# Giai đoạn 1 — Nền tảng: đăng nhập, phân quyền, tài khoản, nhật ký

> Đọc `00-context.md` trước. Giai đoạn này chưa có lớp học hay học sinh.

## Mục tiêu

Có khung ứng dụng chạy được: đăng nhập, 3 vai trò, kiểm soát quyền 2 lớp, quản lý tài khoản, ghi nhật ký thao tác.

## Thực thể

**User**: `id`, `username` (unique), `password_hash`, `role` (`ADMIN` | `TEACHER` | `FAMILY`), `status` (`ACTIVE` | `LOCKED`), `must_change_password` (bool), `failed_login_count`, `locked_until`, `last_login`, `created_at`.

**AuditLog**: `id`, `user_id`, `action`, `table_name`, `record_id`, `old_value` (JSON), `new_value` (JSON), `ip`, `created_at`.

(`Teacher` và `AccountStudent` được tạo ở giai đoạn 2.)

## Chức năng

| Mã | Chức năng | Chi tiết |
| --- | --- | --- |
| AD-01 | Quản lý tài khoản | Admin tạo tài khoản `TEACHER` / `FAMILY` / `ADMIN`; cấp mật khẩu tạm và bắt buộc đổi ở lần đăng nhập đầu; khóa / mở khóa; đặt lại mật khẩu |
| — | Đăng nhập, đăng xuất | Username + mật khẩu; phiên có hạn (JWT hoặc session) |
| — | Quên / đổi mật khẩu | Đổi mật khẩu khi đã đăng nhập; quên mật khẩu do Admin đặt lại (chưa cần gửi email) |
| — | Hồ sơ cá nhân | Mọi vai trò sửa thông tin liên hệ của mình |
| — | Điều hướng theo vai trò | Sau đăng nhập chuyển vào `/admin`, `/teacher` hoặc `/family` |
| AD-13 | Nhật ký thao tác | Middleware ghi `AuditLog` cho thao tác tạo / sửa / xóa; Admin xem và lọc theo người, ngày, bảng |

## Quy tắc áp dụng

- BR-01 username duy nhất; BR-02 khóa tạm 15 phút sau 5 lần sai.
- Mật khẩu tối thiểu 8 ký tự; lưu bằng bcrypt.
- Kiểm tra quyền bằng guard / middleware tập trung (vai trò). Chuẩn bị sẵn cơ chế lọc phạm vi dữ liệu (giáo viên / gia đình) để giai đoạn sau dùng lại.
- Không xóa cứng tài khoản; chỉ khóa.

## Màn hình

Đăng nhập; Đổi mật khẩu; Hồ sơ cá nhân; Admin: Dashboard (rỗng), Tài khoản, Nhật ký hệ thống. Khung giao diện riêng cho `/teacher` và `/family` (chỉ trang chủ rỗng).

## Tiêu chí nghiệm thu

- [ ] Admin tạo được tài khoản mỗi vai trò; người mới bị buộc đổi mật khẩu lần đầu.
- [ ] Sai mật khẩu 5 lần thì bị khóa 15 phút.
- [ ] `TEACHER` / `FAMILY` gọi API của Admin nhận 403.
- [ ] Mỗi thao tác tạo / sửa tài khoản có một dòng `AuditLog` với giá trị cũ / mới.
- [ ] Có test tự động cho đăng nhập, khóa tạm, và phân quyền theo vai trò.

## Ngoài phạm vi

Đăng nhập mạng xã hội, xác thực 2 bước, gửi email / SMS.
