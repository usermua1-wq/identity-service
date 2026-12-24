| `report` | Báo cáo và xuất Excel, không có dữ liệu riêng | 512 MB |
# Đưa hệ thống lên live

Tài liệu để nghiên cứu và làm theo khi có máy chủ. Viết ngày 2026-12-24, lúc **chưa có VPS, tên miền hay CI/CD**. Mọi file cấu hình đã có sẵn trong repo; phần còn lại là những việc chỉ bạn làm được (mua máy chủ, tên miền, tạo khóa).

## 1. Tóm tắt

Cả hệ thống chạy trên **một máy chủ Linux** bằng Docker Compose:

```
Trình duyệt ──HTTPS──> web (Caddy) ──/api──> gateway ──> identity ──> mysql
 (80, 443)             file giao diện                ├─> log ───────> file txt
                                                     ├─> report ────> identity, finance
                                                     └─> finance ───> mysql, identity
```

| Thành phần | Vai trò | Bộ nhớ tối đa |
| --- | --- | --- |
| `web` | Caddy: tự xin và gia hạn chứng chỉ HTTPS, trả file giao diện, chuyển `/api` vào gateway | 128 MB |
| `gateway` | Kiểm tra token, giới hạn tần suất, chống flood | 512 MB |
| `identity` | Nghiệp vụ chính, các job hằng đêm | 1 GB |
| `log` | Nhật ký truy vấn, ghi ra file `.txt` trong volume `query-logs` (tối đa khoảng 200 MB, giữ 3 ngày) | 512 MB |
| `finance` | Mức phí, phiếu thu, thanh toán, công nợ; job lập phiếu và nhắc nợ | 640 MB |
| `mysql` | MySQL 8.4, hai database `identity_service` và `finance_service`, mỗi cái một tài khoản riêng | 1 GB |

Chỉ `web` mở cổng ra ngoài. Các service khác và MySQL nằm trong mạng nội bộ của Docker.

**Vì sao chọn cách này:** một trung tâm chỉ cần một máy chủ; Docker Compose dễ hiểu, dễ chuyển nhà cung cấp, không cần Kubernetes. Caddy được chọn thay nginx vì tự lo chứng chỉ HTTPS. MySQL 8.4 vì là bản hỗ trợ dài hạn, còn bản 8.0 đã hết hỗ trợ từ tháng 4/2026. Nhược điểm: máy chủ hỏng là cả web ngừng cho đến khi dựng lại từ bản sao lưu.

### Các file

| File | Dùng để |
| --- | --- |
| `*/Dockerfile` | Đóng gói từng service và giao diện |
| `*/src/main/resources/application-prod.yaml` | Khác biệt khi chạy live (không in SQL, bắt buộc có `ADMIN_PASSWORD`, tắt êm…) |
| `deploy/compose.yml` | Toàn bộ hệ thống |
| `deploy/Caddyfile` | HTTPS, header bảo mật, đường đi của request |
| `deploy/.env.example` | Mẫu cấu hình; file thật là `deploy/.env`, không bao giờ đưa vào Git |
| `deploy/init-env.sh` | Tạo `.env` với khóa ngẫu nhiên mới |
| `deploy/deploy.sh` | Cài lần đầu, cập nhật, quay lại bản cũ |
| `deploy/backup.sh`, `deploy/restore.sh` | Sao lưu và khôi phục |
| `deploy/mysql/init-databases.sh` | Tạo database và tài khoản, chạy một lần ở lần khởi động đầu |
| `.github/workflows/ci.yml` | Tự chạy test mỗi lần push |
| `.github/workflows/deploy.yml` | Đóng gói và cập nhật máy chủ, **chỉ chạy khi bấm tay** |

## 2. Việc cần làm trước khi mua máy chủ

- [ ] **Quyết định repo GitHub công khai hay riêng tư.** Repo đang **công khai**. `PROGRESS.md` ghi mật khẩu admin chạy thử, và lịch sử Git còn khóa cũ. Nên chuyển sang riêng tư: GitHub → Settings → General → Danger Zone → Change visibility.
- [ ] **Không dùng lại mật khẩu hay khóa nào của máy phát triển** cho bản live. `init-env.sh` đã tạo khóa mới hoàn toàn; chỉ cần đừng đặt lại `Admin@12345`.
- [ ] **Tên miền** (`.vn` cần giấy tờ, `.com` thì không).
- [ ] **Máy chủ (VPS):** Ubuntu 24.04, **2 vCPU, 8 GB RAM, ổ 40 GB trở lên**. Tổng giới hạn bộ nhớ của các container là khoảng 4,3 GB, nên 4 GB RAM là không đủ. Ưu tiên máy đặt tại Việt Nam hoặc Singapore để truy cập nhanh, và nhà cung cấp có snapshot. Chọn CPU x86-64: workflow chỉ đóng gói cho loại này.
- [ ] **Nơi chứa bản sao lưu ngoài máy chủ** (Google Drive, S3, Backblaze…).
- [ ] **Pháp lý:** hệ thống giữ dữ liệu cá nhân của trẻ em. Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 có hiệu lực từ 01/01/2026. Cần đọc hoặc hỏi người có chuyên môn về: sự đồng ý của phụ huynh, thời gian lưu, quyền xem và xóa dữ liệu, nghĩa vụ khi lộ dữ liệu, và việc đặt máy chủ hoặc bản sao lưu ở nước ngoài. Tài liệu này không thay thế tư vấn pháp lý.

## 3. Cài máy chủ (một lần)

Trỏ bản ghi DNS **A** của tên miền về IP máy chủ trước; Caddy cần tên miền đã trỏ đúng thì mới xin được chứng chỉ.

Đăng nhập `root` lần đầu, rồi:

```bash
# Cập nhật, tự vá lỗi bảo mật
apt update && apt upgrade -y && apt install -y ufw unattended-upgrades curl git rclone
dpkg-reconfigure -plow unattended-upgrades
timedatectl set-timezone Asia/Ho_Chi_Minh

# Docker, theo script chính thức (hoặc các bước ở docs.docker.com/engine/install/ubuntu)
curl -fsSL https://get.docker.com -o get-docker.sh && less get-docker.sh && sh get-docker.sh

# Tài khoản để deploy
adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy            # lưu ý: quyền docker tương đương quyền root
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
nano /home/deploy/.ssh/authorized_keys      # dán khóa công khai SSH của bạn
chown deploy: /home/deploy/.ssh/authorized_keys && chmod 600 /home/deploy/.ssh/authorized_keys
install -d -o deploy -g deploy /opt/tutoring-center

# Tường lửa: chỉ SSH và web
ufw allow OpenSSH && ufw allow 80/tcp && ufw allow 443 && ufw enable
```

**Mở một cửa sổ khác, thử `ssh deploy@<ip>` thành công rồi** mới tắt đăng nhập bằng mật khẩu: tạo `/etc/ssh/sshd_config.d/00-hardening.conf` gồm `PasswordAuthentication no` và `PermitRootLogin no`, rồi `systemctl restart ssh`.

> **Bẫy:** cổng khai báo `ports:` trong Docker **bỏ qua ufw**. Vì vậy đừng bao giờ thêm `ports:` cho mysql, identity, log hay gateway trong `compose.yml`.

## 4. Chạy lần đầu

### Cách A: build ngay trên máy chủ (đơn giản nhất, chưa cần CI/CD)

Bằng tài khoản `deploy`:

```bash
git clone https://github.com/usermua1-wq/identity-service.git /opt/tutoring-center
cd /opt/tutoring-center/deploy
./init-env.sh tenmien.vn email-cua-ban@example.com    # in ra mật khẩu admin lần đầu
nano .env                                             # điền BANK_*, MAIL_* nếu có
./deploy.sh --build
```

Repo riêng tư thì cần thêm deploy key (GitHub → repo → Settings → Deploy keys). Build tốn nhiều bộ nhớ; máy 4 GB nên có thêm 2 GB swap.

### Cách B: qua GitHub Actions (nên dùng về lâu dài)

GitHub build sẵn image, máy chủ chỉ tải về. Xem mục 5.

### Ngay sau khi chạy

- [ ] Mở `https://tenmien.vn`, đăng nhập `admin` bằng mật khẩu vừa in ra và đổi ngay.
- [ ] **Cất một bản `deploy/.env` ở nơi an toàn** (trình quản lý mật khẩu). Mất file này thì không vào được database.
- [ ] Hệ thống → Sao lưu: bấm sao lưu, tải về thử.
- [ ] Từ máy khác, kiểm tra cổng 3306, 8080, 8090, 8888 không vào được: `curl -m 5 http://tenmien.vn:8080` phải báo lỗi.
- [ ] Nhập danh mục (môn, cấp độ, phòng, trường), rồi giáo viên, học sinh.
- [ ] Đặt lịch sao lưu (mục 7) và theo dõi (mục 8).

Database live bắt đầu **trống**. Muốn mang dữ liệu từ máy phát triển lên: sao lưu trên máy đó bằng màn Sao lưu, chép file vào `deploy/` rồi chạy `./restore.sh backup-....sql`. File phải có đủ hai database, tức là sao lưu sau khi máy đó đã chạy `finance-service` (từ 2026-12-24); file cũ hơn bị từ chối. Khi đó mật khẩu admin là mật khẩu cũ, **phải đổi ngay**.

## 5. CI/CD bằng GitHub Actions

**CI** (`ci.yml`) tự chạy khi push lên `develop`, `master` hoặc có pull request: test cả năm service, test riêng với MySQL 8.4 thật, test và build giao diện, đóng gói image rồi khởi động thử cả hệ thống (trừ HTTPS).

**Deploy** (`deploy.yml`) chỉ chạy khi bấm tay: Actions → Deploy → Run workflow. Nút này chỉ hiện khi file đã có ở nhánh mặc định của repo. Workflow chạy lại toàn bộ test, đẩy image lên `ghcr.io`, rồi SSH vào máy chủ chạy `deploy.sh <mã commit>`. Khi chưa đặt `DEPLOY_HOST`, nó dừng sau bước đẩy image.

Cần cài một lần, sau khi có máy chủ:

1. Tạo khóa SSH chỉ dùng cho GitHub: `ssh-keygen -t ed25519 -f github-deploy -N ""`. Thêm `github-deploy.pub` vào `authorized_keys` của `deploy`.
2. GitHub → Settings → Secrets and variables → Actions:
   - Variables: `DEPLOY_HOST` (IP hoặc tên miền), `DEPLOY_USER` (`deploy`).
   - Secrets: `DEPLOY_SSH_KEY` (nội dung file `github-deploy`), `DEPLOY_KNOWN_HOSTS` (kết quả `ssh-keyscan -t ed25519 <host>`, đối chiếu với `ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub` trên máy chủ).
   - Xong thì xóa khóa riêng khỏi máy bạn.
3. GitHub → Settings → Environments → `production` → Required reviewers (nếu gói của bạn hỗ trợ): thêm một bước xác nhận trước khi đụng tới live.
4. Trên máy chủ cần `deploy/.env` trước lần chạy đầu: chép thư mục `deploy/` lên `/opt/tutoring-center/deploy` rồi chạy `init-env.sh`.
5. Nếu image ở chế độ riêng tư: tạo Personal access token (classic) chỉ có quyền `read:packages`, rồi trên máy chủ chạy `docker login ghcr.io -u <tên GitHub>`.

## 6. Cập nhật và quay lại bản cũ

`deploy.sh` làm lần lượt: tải (hoặc build) image, **sao lưu database**, khởi động, chờ mọi service báo khỏe, gọi thử qua HTTPS. Web ngừng khoảng 1–2 phút, nên cập nhật ngoài giờ học. Tránh 0h30–2h30 vì có job sao lưu, sinh buổi học và lập phiếu thu.

- Cách A: `git pull && ./deploy.sh --build`. Cách B: bấm Run workflow.

### Quay lại bản cũ

`./deploy.sh <tag cũ>` (tag cũ được in ra ở mỗi lần deploy). Với bản build tại chỗ (`local-…`), lệnh `pull` không tìm thấy image trên mạng, nên dùng: sửa `IMAGE_TAG` trong `.env` rồi `docker compose up -d --wait`.

**Database không tự quay lại.** Flyway chỉ đi tới. Nếu bản mới có file `V<n>__….sql`, bản cũ có thể không khởi động được (Hibernate kiểm tra cấu trúc bảng); khi đó phải `./restore.sh` bản sao lưu ngay trước khi cập nhật, và **mất dữ liệu nhập từ lúc đó**. Cách an toàn: mỗi migration chỉ thêm bảng hoặc cột cho phép null; việc xóa để ở bản sau.

## 7. Sao lưu và khôi phục

Mỗi file sao lưu chứa **cả hai database**, chụp cùng một thời điểm; khôi phục luôn đi cả đôi để phiếu thu khớp với học sinh. Có hai lớp:

1. **Trong ứng dụng:** mỗi đêm 0h30, giữ 7 bản; Admin tải về ở màn Sao lưu.
2. **Trên máy chủ:** `backup.sh`, giữ 14 bản (`BACKUP_KEEP`), chép ra ngoài nếu có `BACKUP_REMOTE`.

Cả hai lớp mặc định **nằm trên cùng máy chủ**, máy hỏng là mất hết. Vì vậy phải cài bước chép ra ngoài: chạy `rclone config` bằng tài khoản `deploy`, tạo một remote cho nơi lưu, rồi thêm một remote loại **crypt** bọc lên trên để mã hóa (dữ liệu trẻ em, không để bản rõ trên Drive). Đặt `BACKUP_REMOTE=ten-remote-crypt:` trong `.env` và cất mật khẩu crypt cùng chỗ với `.env`.

`crontab -e` của tài khoản `deploy`:

```cron
0 3 * * * /opt/tutoring-center/deploy/backup.sh >> /opt/tutoring-center/deploy/backup.log 2>&1
```

Script chỉ xóa bản cũ trên máy chủ; bản ở nơi lưu ngoài cần đặt thời hạn xóa riêng.

**Khôi phục:** `./restore.sh backups/db-….sql.gz`, gõ `RESTORE` để xác nhận. Script tự sao lưu trạng thái hiện tại trước, và từ chối file sao lưu bị thiếu. **Mỗi tháng nên khôi phục thử một lần trên máy khác**: bản sao lưu chưa từng thử thì chưa chắc dùng được.

Máy chủ mất hẳn: cài máy mới (mục 3), chép `.env` cũ vào, `./deploy.sh`, rồi `./restore.sh` bản mới nhất.

## 8. Theo dõi hằng ngày

| Việc | Lệnh hoặc cách làm |
| --- | --- |
| Trạng thái | `docker compose ps` (trong `deploy/`), mọi dòng phải `healthy` hoặc `Up` |
| Log | `docker compose logs --tail 200 -f identity` (hoặc `gateway`, `web`, `log`, `mysql`) |
| Bộ nhớ, ổ đĩa | `docker stats --no-stream`, `df -h` |
| Dọn image cũ | `docker image prune -a --filter "until=720h"` (giữ được bản đang chạy) |
| Vào database | `docker compose exec mysql mysql -uidentity_app -p identity_service` |
| Xem file nhật ký truy vấn | `docker compose exec log ls -lh logs` |

- Đăng ký một dịch vụ báo web chết (UptimeRobot, Better Stack…), theo dõi `https://tenmien.vn/api/v1/identity/me`: **trả 401 là đang chạy tốt**. Trang chủ không phản ánh được backend.
- Service tự khởi động lại khi lỗi hoặc khi máy chủ khởi động lại. Docker không tự khởi động lại service chỉ vì nó báo `unhealthy`.
- Image nền (Java, MySQL, Caddy) cũng cần vá lỗi: mỗi tháng deploy lại một lần. Cách A thêm `docker compose build --pull` trước.

## 9. Bảo mật và Cloudflare

Đã có sẵn: HTTPS và HSTS, Content-Security-Policy, khóa riêng cho từng môi trường, `identity` dùng tài khoản MySQL chỉ thấy database của mình, container không chạy bằng root (trừ Caddy và MySQL chính thức), gateway chống flood (xem `PROGRESS.md`, "Chống DDoS").

### Cloudflare

Nên bật khi web đã chạy ổn; đây là lớp chống tấn công băng thông mà máy chủ không tự làm được.

1. Chuyển DNS sang Cloudflare, bật đám mây cam. SSL/TLS chọn **Full (strict)**.
2. Trong `deploy/Caddyfile`, bỏ dấu `#` ở hai dòng `trusted_proxies`, `client_ip_headers` và điền dải IP từ <https://www.cloudflare.com/ips/>. **Bỏ qua bước này thì mọi người dùng bị tính theo IP của Cloudflare**, dễ bị chặn nhầm. Rồi `docker compose restart web`.
3. Chỉ cho Cloudflare vào cổng 80/443, bằng **tường lửa của nhà cung cấp VPS** (ufw không chặn được cổng của Docker).
4. Không đổi `trusted-proxies` của gateway: Caddy luôn gửi đúng một địa chỉ là IP thật.

Giới hạn số kết nối theo IP của gateway không có tác dụng khi đứng sau Caddy; giới hạn tần suất và số request cùng lúc theo IP vẫn hoạt động.

## 10. Đã thử gì, chưa thử gì

Máy phát triển không có Docker, nên ngày 2026-12-24 đã chạy **bản đóng gói thật với cấu hình `prod`** ngoài container, trên MySQL 8.0 tạm và Caddy 2.11 với đúng `Caddyfile`:

- ✅ Từ database trống: script tạo tài khoản, Flyway tạo bảng, ba service khởi động.
- ✅ Qua HTTPS: đăng nhập, đổi mật khẩu, ghi dữ liệu, sao lưu, nhật ký truy vấn; trang mở bằng Chrome không có lỗi.
- ✅ Header `X-Forwarded-For` giả bị bỏ; `/internal/**` và `/actuator` không lộ ra ngoài; Origin lạ bị chặn.
- ✅ `backup.sh`, `restore.sh`, `deploy.sh` với lệnh `docker` giả lập; `compose.yml`, `Caddyfile` và hai workflow qua được công cụ kiểm tra.
- ❌ `finance` và `report` thêm sau lần thử này: chưa thử trong Docker. Riêng quyền của hai tài khoản MySQL, lệnh sao lưu và khôi phục cả hai database đã thử trên MySQL 8.0.
- ❌ Từ 2026-12-24, sau lần thử này, `log` đổi từ MySQL sang file `.txt`; bản đóng gói mới chưa thử trong Docker.
- ❌ **Chưa thử:** build và chạy image Docker, MySQL 8.4, xin chứng chỉ thật, gửi email thật, workflow deploy, tải nhiều người dùng. CI sẽ kiểm tra hai mục đầu ở lần push đầu tiên: **xem CI xanh rồi hãy mua máy chủ.**

**Lỗi đã phát hiện và sửa nhờ lần thử này:** `identity-service` ghi cứng CORS cho `localhost:5173`, nên trên tên miền thật mọi lệnh đăng nhập sẽ bị 403. Ngoài ra nút Sao lưu nay chạy được với tài khoản MySQL ít quyền (`--no-tablespaces`).

## 11. Hạn chế đã biết

- Đăng nhập hết hạn sau 1 giờ, người dùng phải đăng nhập lại (giao diện chưa tự gia hạn).
- Chỉ chạy được **một** bản gateway và một bản identity: bộ đếm tần suất nằm trong bộ nhớ, và job hằng đêm sẽ chạy trùng nếu có hai bản.
- Test theo vai trò còn thiếu một số phần, xem `PROGRESS.md`, "Rà soát test theo 3 vai trò". Nên bổ sung mục 1 (phạm vi dữ liệu) trước khi có người dùng thật.
- Giao diện tải font từ Google Fonts, tức là Google thấy IP người truy cập.

## 12. Tài liệu đọc thêm

- [Docker Compose](https://docs.docker.com/compose/) · [Docker và tường lửa](https://docs.docker.com/engine/network/packet-filtering-firewalls/) · [Cài Docker trên Ubuntu](https://docs.docker.com/engine/install/ubuntu/)
- [Caddyfile](https://caddyserver.com/docs/caddyfile) · [HTTPS tự động của Caddy](https://caddyserver.com/docs/automatic-https)
- [GitHub Actions](https://docs.github.com/actions) · [GitHub Container Registry](https://docs.github.com/packages/working-with-a-github-packages-registry/working-with-the-container-registry)
- [rclone crypt](https://rclone.org/crypt/) · [Cloudflare: bảo vệ máy chủ gốc](https://developers.cloudflare.com/fundamentals/basic-tasks/protect-your-origin-server/)
- [Luật 91/2025/QH15](https://thuvienphapluat.vn/van-ban/Bo-may-hanh-chinh/Luat-Bao-ve-du-lieu-ca-nhan-2025-so-91-2025-QH15-625628.aspx)
