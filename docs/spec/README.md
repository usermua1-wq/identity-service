# Web quản lý trung tâm học thêm — bộ đặc tả chia giai đoạn

Bộ tài liệu này dành cho AI viết code trong terminal (Claude Code hoặc tương tự). Mỗi file là một giai đoạn nhỏ, làm xong mới sang giai đoạn sau.

| File | Nội dung | Phụ thuộc |
| --- | --- | --- |
| `00-context.md` | Vai trò, ma trận phân quyền, quy tắc chung, yêu cầu phi chức năng | — (đọc trước mọi giai đoạn) |
| `phase-1-nen-tang.md` | Đăng nhập, 3 vai trò, tài khoản, nhật ký | 00 |
| `phase-2-lop-hoc-sinh.md` | Danh mục, giáo viên, học sinh, lớp, ghi danh | 1 |
| `phase-3-buoi-hoc.md` | Buổi học, điểm danh, báo nghỉ, học bù | 1–2 |
| `phase-4-hoc-phi.md` | Học phí, phiếu thu, thanh toán, công nợ | 1–3 |
| `phase-5-hoc-tap.md` | Nhận xét, bài tập, bài kiểm tra | 1–3 |
| `phase-6-hoan-thien.md` | Thông báo, tin nhắn, cảnh báo, báo cáo, xuất Excel | 1–4 |

## Cách dùng trong terminal

1. Đặt cả thư mục này vào dự án, ví dụ `docs/spec/`. Nên ghi vào `CLAUDE.md` của dự án một dòng: "Đặc tả nằm ở docs/spec/, luôn đọc 00-context.md trước."
2. Quyết định công nghệ **một lần** (xem cuối `00-context.md`), rồi bắt đầu từ giai đoạn 1.
3. Mỗi giai đoạn dùng một phiên làm việc riêng với lệnh mẫu:

```
Đọc docs/spec/00-context.md và docs/spec/phase-N-....md.
Lập kế hoạch ngắn trước, đợi tôi đồng ý, rồi làm đúng phạm vi giai đoạn này.
Không làm phần "Ngoài phạm vi". Viết test theo mục "Tiêu chí nghiệm thu".
Xong thì chạy test và báo cáo từng tiêu chí đã đạt / chưa đạt.
```

4. Kiểm tra từng tiêu chí nghiệm thu rồi mới sang giai đoạn tiếp theo.

## Quy ước dùng chung

- Mã `AD-xx`, `GV-xx`, `PH-xx` là mã chức năng của Admin, Giáo viên, Phụ huynh/Học sinh; `BR-xx` là mã quy tắc nghiệp vụ.
- Các con số mặc định (24 giờ, 2 buổi bù mỗi tháng, ngày 1 hàng tháng…) là giá trị cấu hình, không hard-code.
- Nếu đặc tả mâu thuẫn hoặc thiếu thông tin, AI phải **hỏi lại** thay vì tự đoán.
