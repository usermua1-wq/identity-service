# log-service: tài liệu kỹ thuật

Ghi lại **các câu SQL của từng thao tác người dùng** (tìm kiếm, xem, lưu…), **mỗi lần gọi API là một bản ghi** chứa mọi câu SQL nó đã chạy, viết lại cho dễ đọc (có giá trị tham số thật và tên tham số bên cạnh), và cho Admin tìm kiếm theo module, API và chi tiết của câu lệnh.

- Mã nguồn: `log-service/` (Maven project riêng, Java 21, Spring Boot 3.3.5, package `com.devteria.log_service`).
- Cổng **8090**, context path `/log`. Client đi qua gateway: `http://<gateway>:8888/api/v1/log/**`.
- Lưu trữ: **file `.txt`** trong `log-service/logs/`, không dùng CSDL (từ 2026-12-24; trước đó là MySQL `log_service`). Xem mục 8.
- Màn hình: Admin → Hệ thống → **Nhật ký truy vấn** (`/admin/query-logs`, `frontend/src/pages/admin/QueryLogsPage.tsx`).

## 1. Kiến trúc và luồng ghi

```
identity-service                                          log-service (8090)
  Hibernate → DataSource (datasource-proxy)                 POST /log/internal/queries (X-Ingest-Key)
      │ afterQuery                                              ▼
      ▼                                                      IngestService → QueryRenderer, SqlFormatter, ApiNames
  QueryCaptureListener → QueryLogContext (của request)          ▼
      │ hết request: QueryLogFilter gom thành 1 RequestEvent  logs/queries-*.txt  
      ▼                                                         ▲
  QueryLogBuffer → QueryLogShipper ── HTTP JSON, mỗi 1 s ──►    │
frontend ──► api-gateway /api/v1/log/** ──► GET /log/queries, /log/queries/{id}, /log/facets
                                          (AdminOnlyInterceptor hỏi identity GET /identity/me)
```

### 1.1 Phía service được ghi (identity-service, package `querylog`)

Chỉ bật khi `app.query-log.enabled: true` (`QueryLogConfig` có `@ConditionalOnProperty`). Trong test thì tắt.

**Chỉ ghi thao tác của người dùng.** Không ghi:
- câu chạy ngoài request: job, khởi động, việc chạy nền;
- câu chạy trước controller (kiểm tra token, nạp tài khoản);
- lời gọi do giao diện hoặc gateway tự chạy, liệt kê ở `app.query-log.ignored-apis` (`METHOD /mẫu/đường/dẫn`): `/auth/verify`, `/me`, đếm thông báo chưa đọc, tải lại tin nhắn…;
- request không chạy câu SQL nào.

| Lớp | Việc |
| --- | --- |
| `QueryLogConfig` | Một `BeanPostProcessor` (static) bọc mọi `DataSource` bằng `ProxyDataSourceBuilder` (thư viện `net.ttddyy:datasource-proxy`). Listener được lấy lười (lazy) khi có câu đầu tiên, nên việc bọc không kéo theo bean khác quá sớm. Lớp này cũng đăng ký filter, interceptor và shipper. |
| `QueryCaptureListener` | Chạy sau mỗi câu lệnh JDBC, chỉ ghi khi request đang ở controller. Lấy SQL (có dấu `?`), thời gian chạy, thành công hay lỗi, và giá trị tham số từ các thao tác `setXxx(index, value)`; `setNull` cho ra `null`. Câu batch cho ra một câu cho mỗi bộ giá trị (thời gian tính ở câu đầu). Giá trị dài hơn `max-param-length` bị cắt. Lỗi của việc ghi bị nuốt, không bao giờ làm hỏng câu lệnh gốc. |
| `QueryLogFilter` | Filter Servlet ngoài cùng. Mở `QueryLogContext` (ThreadLocal); khi request kết thúc thì gom thành một `RequestEvent` kèm method, path, **pattern** đã khớp, status, `X-Request-Id` và username. Giữ tối đa `max-queries-per-request` câu, phần dư chỉ đếm (`omitted`). |
| `QueryLogUserInterceptor` | `preHandle`: bắt đầu ghi (controller sắp chạy) và lấy username. |
| `QueryLogBuffer` | `ArrayBlockingQueue` dung lượng `queue-capacity`. **Không bao giờ chặn**: hàng đầy thì bỏ bản ghi mới và đếm số bị bỏ. |
| `QueryLogShipper` | Thread daemon riêng tên `query-log-shipper`, không dùng scheduler của ứng dụng nên không làm trễ các job. Mỗi `flush-interval` gửi các lô tối đa `batch-size` bản ghi bằng `POST` kèm `X-Ingest-Key`. Nếu log-service không trả lời thì bỏ lô đó và ghi cảnh báo tối đa mỗi phút một lần. Khi tắt ứng dụng, gửi nốt những gì còn lại. |

Vì sao chọn datasource-proxy: thư viện này bọc ở tầng JDBC, nên bắt được mọi câu, gồm cả câu của Hibernate, Spring Data, `JdbcTemplate`, câu batch và DDL. Nó lấy được giá trị thật của từng tham số, đo được thời gian chạy và không phải sửa code nghiệp vụ. `show-sql` của Hibernate thì chỉ in ra câu có dấu `?`, không có giá trị, và không gắn được với request.

Không có vòng lặp: log-service không tự ghi câu SQL của chính nó (nó không bọc DataSource, `show-sql: false`), và việc gửi lô của shipper là gọi HTTP, không phải SQL.

**Xem log không sinh ra log.** Mỗi lần mở màn Nhật ký truy vấn, gateway gọi `/auth/verify` và `AdminOnlyInterceptor` gọi `/me`, đều chạy SQL trong identity-service. Hai lời gọi này mang header `X-Query-Log: off`, và `QueryLogFilter` bỏ mọi câu của request có header đó. Gateway chỉ gắn header cho các đường dẫn trong `app.gateway.unlogged-paths` (mặc định `/api/v1/log/**`) và luôn xóa header này khỏi request của client, nên người dùng không tự tắt được việc ghi log.

### 1.2 Phía log-service

| Package | Lớp |
| --- | --- |
| `ingest` | `IngestController` (`POST /internal/queries`), `IngestService` (định dạng rồi lưu), `ParamLiterals` (viết giá trị thành literal MySQL, che giá trị nhạy cảm), `QueryRenderer` (định dạng SQL kèm giá trị), `RequestEvent` (dữ liệu gửi lên), `RetentionJob` (gọi `LogFiles.purge` mỗi giờ) |
| `storage` | `LogFiles` (ghi, đọc, xóa file), `RequestLog` (thông tin một thao tác), `StoredQuery` (một câu SQL đã lưu) |
| `sql` | `SqlTokenizer`, `SqlAliases` (thay alias của Hibernate bằng tên bảng), `SqlKeywords`, `ParamNamer`, `SqlFormatter` |
| `naming` | `ApiNames` (quy ước đặt tên API) |
| `search` | `QueryLogController`, `QueryLogSearchService`, `QueryLogMatcher` (so một bản ghi với bộ lọc), `QueryLogFilter`, `QueryLogDTOs` |
| `security` | `AdminOnlyInterceptor` |
| `config`, `error`, `dto` | `AppLogProperties`, `AppConfig`, `WebConfig`, `ErrorCode`, `GlobalExceptionHandler`, `ApiResponse`, `PageDTO` |

Mỗi lần tìm là đọc lần lượt các file; không có chỉ mục hay bộ nhớ đệm nào phải giữ khớp với file.

## 2. Quy ước đặt tên API (dùng cho tìm kiếm)

### 2.1 Nguồn tham khảo

- Google API Improvement Proposals (AIP), hướng dẫn thiết kế API của Google:
  - [AIP-121](https://google.aip.dev/121): thiết kế hướng tài nguyên (collection → resource → sub-collection).
  - [AIP-131](https://google.aip.dev/131) đến [AIP-135](https://google.aip.dev/135): năm phương thức chuẩn `Get`, `List`, `Create`, `Update`, `Delete`.
  - [AIP-136](https://google.aip.dev/136): phương thức tùy biến (custom method), động từ đứng sau tài nguyên, ví dụ `:cancel`, `:publish`.
  - [AIP-190](https://google.aip.dev/190): quy ước đặt tên, gồm lowerCamelCase và danh từ số nhiều cho collection.
- [OpenAPI Specification, `operationId`](https://spec.openapis.org/oas/v3.1.0#operation-object): mỗi thao tác có một tên **duy nhất**, và tên nên theo một quy tắc nhất quán để công cụ dùng được.
- Microsoft REST API Guidelines và Zalando RESTful API Guidelines: dùng danh từ số nhiều cho collection, hành động dùng động từ.

### 2.2 Quy tắc

Tên có dạng **`{khu-vực}.{tài-nguyên}[.{tài-nguyên-con}...].{hành-động}`**. Các phần viết camelCase, nối với nhau bằng dấu chấm.

1. **Khu vực**: đoạn đầu của path, gồm `admin`, `teacher`, `family`, `me`, `auth`. Trong hệ thống này, đoạn đầu cũng chính là vai trò được gọi API đó.
2. **Tài nguyên**: các đoạn chữ của path, bỏ các biến `{id}`, rồi đổi sang camelCase (`fee-plans` thành `feePlans`, `unread-count` thành `unreadCount`).
3. **Hành động**:

| Path kết thúc bằng | GET | POST | PUT/PATCH | DELETE |
| --- | --- | --- | --- | --- |
| biến `{id}` (một tài nguyên) | `get` | `create` | `update` | `delete` |
| danh từ số nhiều (collection) | `list` | `create` | `update` | `delete` |
| từ số ít | `get` | **chính từ đó là động từ** (AIP-136) | `update` | `delete` |

- Số nhiều nghĩa là từ tận cùng bằng `s` nhưng không phải `ss`, cộng với các danh từ không đếm được dùng như collection (`homework`).
- Path chỉ có khu vực (`GET /me`) cho ra `me.get`.
- Khi request không có pattern (ví dụ bị chặn trước khi tới controller), dùng path thật, thay các đoạn trông giống id (số, UUID, hoặc có chứa chữ số) bằng `{id}`.

Ví dụ:

| Endpoint | Tên |
| --- | --- |
| `GET /admin/classes` | `admin.classes.list` |
| `POST /admin/classes` | `admin.classes.create` |
| `GET /admin/classes/{classId}` | `admin.classes.get` |
| `POST /admin/classes/{classId}/close` | `admin.classes.close` |
| `GET /admin/classes/{classId}/students` | `admin.classes.students.list` |
| `DELETE /admin/classes/{classId}/fee-plans/{planId}` | `admin.classes.feePlans.delete` |
| `PUT /teacher/sessions/{sessionId}/attendance` | `teacher.sessions.attendance.update` |
| `POST /admin/invoices/issue-all` | `admin.invoices.issueAll` |
| `GET /me/notifications/unread-count` | `me.notifications.unreadCount.get` |
| `POST /auth/login` | `auth.login` |

Quy tắc này đã chạy thử trên toàn bộ **183 endpoint** của identity-service và không có hai endpoint nào trùng tên.

### 2.3 Áp dụng cho tìm kiếm

- Tên đi từ chung đến riêng, nên tìm **theo tiền tố**: càng gõ chi tiết thì kết quả càng hẹp.
  - `admin`: mọi API của Admin.
  - `admin.classes`: mọi API về lớp.
  - `admin.classes.close`: đúng một API.
- Tiền tố chỉ khớp **trọn từng phần**: `admin.class` không khớp `admin.classes.list`. Quy tắc nằm ở `QueryLogMatcher`.
- Ô API trên màn hình gợi ý mọi tiền tố có thật (lấy từ `/facets`) và cho biết mỗi tiền tố bao gồm bao nhiêu API. Với tên đầy đủ thì hiện thêm method và pattern.
- Bấm vào tên API, người dùng, bảng hoặc request ID trong kết quả thì lọc theo giá trị đó. Bấm request ID là cách xem mọi câu của một request.

## 3. Định dạng SQL

`SqlFormatter.format(sql, renderer)` thực hiện:

1. **Tách token** (`SqlTokenizer`): từ, chuỗi `'...'` (hiểu cả `''` và `\'`), tên trong nháy `"..."` hoặc `` `...` ``, số, `?`, ngoặc, dấu phẩy và toán tử. Comment bị bỏ. Dấu `?` nằm trong chuỗi không bị coi là tham số.
2. **Thay alias của Hibernate** (`SqlAliases`): `u1_0` thành tên bảng thật. Câu chỉ có một bảng thì bỏ luôn tiền tố (`SELECT id FROM users`); nhiều bảng thì ghi `classes.id`; bảng lặp lại thì từ lần thứ hai có alias `users_2`. Alias do người viết đặt và alias của bảng dẫn xuất được giữ nguyên. SQL gốc được lưu vẫn là câu Hibernate thực sự gửi đi. Sau đó **đặt tên tham số** (`ParamNamer`, xem mục 4).
3. **Dàn dòng**:
   - Từ khóa viết HOA; tên bảng, cột và alias giữ nguyên.
   - Mỗi mệnh đề bắt đầu một dòng: `SELECT`, `FROM`, `WHERE`, `JOIN …`, `GROUP BY`, `ORDER BY`, `HAVING`, `LIMIT`, `OFFSET`, `FETCH`, `INSERT INTO`, `VALUES`, `UPDATE`, `SET`, `DELETE FROM`, `UNION`, `FOR UPDATE`.
   - Cột của `SELECT`, phép gán của `SET`, danh sách cột của `INSERT` và các giá trị của `VALUES`: mỗi thứ một dòng, thụt vào 4 ô.
   - Trong `WHERE`/`HAVING`/`ON`, các điều kiện `AND`/`OR` mỗi cái một dòng. Nhóm điều kiện trong ngoặc có `AND`/`OR` bên trong được mở ra, mỗi điều kiện một dòng và thụt thêm một bậc. `BETWEEN x AND y` giữ trên một dòng.
   - Subquery `(SELECT …)` được thụt vào. Ngoặc của hàm (`LOWER(...)`, `COUNT(*)`) và danh sách `IN (...)` giữ trên một dòng.
4. **Thay `?` bằng giá trị** viết dưới dạng literal MySQL, nên dán thẳng vào MySQL Workbench chạy được:
   - chuỗi, ngày, giờ, timestamp: `'...'` (đã escape `'` và `\`);
   - số: viết nguyên;
   - boolean: `TRUE`/`FALSE`;
   - null: `NULL`;
   - byte: `X'hex'`.
   - Giá trị dài hơn `app.format.max-value-length` bị cắt và ghi thêm `…(+n)`. Bảng tham số vẫn giữ giá trị đầy đủ (tối đa 2000 ký tự, đã cắt sẵn từ phía service).
5. **Ghi chú tên tham số** ở cuối mỗi dòng có giá trị: `  --[tên]`. Nếu một dòng có nhiều tham số thì ghi `--[a, b]`; các tên trùng nhau chỉ ghi một lần.
6. Rút ra **loại câu lệnh** (`SELECT`/`INSERT`/`UPDATE`/`DELETE`/`OTHER`; `WITH … SELECT` tính là `SELECT`) và **danh sách bảng**: tên đứng sau `FROM`, `JOIN`, `INTO`, `UPDATE`, nhưng không tính `FOR UPDATE`.

Ví dụ thật (identity-service, `GET /admin/students?q=an`):

```sql
SELECT
    COUNT(id)
FROM students
WHERE (
        LOWER(full_name) LIKE '%an%' ESCAPE ''  --[full_name]
        OR LOWER(code) LIKE '%an%' ESCAPE ''  --[code]
        OR parent_phone LIKE '%an%' ESCAPE ''  --[parent_phone]
    )
```

```sql
UPDATE users
SET
    failed_login_count = 0,  --[failed_login_count]
    last_login = '2026-12-21 17:22:04.104027300',  --[last_login]
    password_hash = '***',  --[password_hash]
    username = 'admin'  --[username]
WHERE id = '65a2bfb4-a9d5-42ca-b016-4280aea97aeb'  --[id]
```

## 4. Cách đặt tên tham số

JDBC chỉ biết **vị trí** của tham số (`?` thứ 1, 2, …). Tên của tham số được suy ra từ câu SQL, theo thứ tự ưu tiên:

| Mẫu | Tên |
| --- | --- |
| `INSERT INTO t (a, b) VALUES (?, ?)` | cột cùng vị trí: `a`, `b` |
| `x.col = ?`, `<>`, `!=`, `<`, `>`, `<=`, `>=`, `SET col = ?` | `col` |
| `col LIKE ?`, `LOWER(col) LIKE LOWER(?)`, `col NOT LIKE ?` | `col` |
| `col IN (?, ?)`, `col BETWEEN ? AND ?` | `col` cho từng dấu `?` |
| `LIMIT ?` / `LIMIT ?, ?` (MySQL: offset, count) / `OFFSET ?` / `FETCH FIRST ? ROWS` | `limit` / `offset, limit` / `offset` / `limit` |
| `? = col` | `col` |
| còn lại (ví dụ trong `CASE`) | `param{n}` |

Alias của bảng và dấu nháy bị bỏ, tên viết thường: `u1_0.username` thành `username`.

Hibernate không giữ tên tham số của JPQL khi xuống tầng JDBC. Vì vậy tên ở đây là **tên cột**, thứ người đọc SQL cần biết nhất.

## 5. API

Mọi câu trả lời có dạng `ApiResponse` (`code` 1000 khi thành công, bỏ các field null), giống identity-service.

### 5.1 Nội bộ (giữa các service), không đi qua gateway

`POST /log/internal/queries`, header `X-Ingest-Key: <app.ingest-key>`, body là một mảng tối đa `ingest-max-batch` (1000) thao tác:

```json
[{
  "service": "identity-service", "occurredAt": "2026-12-22T10:22:07.070Z",
  "httpMethod": "GET", "path": "/admin/users", "pathPattern": "/admin/users", "httpStatus": 200,
  "requestId": "…", "username": "admin", "omitted": 0,
  "queries": [{
    "sql": "select u1_0.id from users u1_0 where u1_0.username=?",
    "params": [{ "type": "string", "value": "admin" }],
    "durationMs": 3, "success": true, "error": null
  }]
}]
```

- `type` là một trong: `string`, `number`, `boolean`, `null`, `date`, `time`, `timestamp`, `bytes` (hex), `object`.
- Tên API do log-service tự đặt từ method và pattern. Thao tác không có câu SQL nào thì bị bỏ qua.
- Trả về `{"result": {"accepted": n}}`.
- Lỗi: 3001 (sai key), 3004 (quá nhiều câu trong một lô).
- Key được so sánh trong thời gian hằng (`MessageDigest.isEqual`), để không lộ thông tin qua thời gian phản hồi.

### 5.2 Tìm kiếm (chỉ ADMIN)

Qua gateway: `/api/v1/log/...`.

| Method | Path | Tên API | Mô tả |
| --- | --- | --- | --- |
| GET | `/log/queries` | `queries.list` | Danh sách, mới nhất trước, `PageDTO` (`items`, `page` tính từ 0, `size` từ 1 đến 200, mặc định 50, `totalElements`, `totalPages`). Mỗi dòng là một thao tác: `queryCount`, `statementTypes`, `tables`, `durationMs` (tổng thời gian SQL). |
| GET | `/log/queries/{id}` | `queries.get` | Chi tiết: `summary` và `queries` theo thứ tự chạy, mỗi câu có `prettySql`, `rawSql`, `params` (`index`, `name`, `type`, `value`), thời gian, lỗi. |
| GET | `/log/facets` | `facets.get` | Giá trị cho các ô lọc: `services`, `apis` (tên, service, method, pattern), `tables`, `statementTypes`. |

Bộ lọc của `/queries` (mọi bộ lọc có giá trị đều kết hợp bằng AND):

| Tham số | Cách khớp |
| --- | --- |
| `from`, `to` | ISO-8601 instant, `from ≤ occurredAt < to` |
| `service` | module, khớp đúng (`identity-service`) |
| `api` | tên API, khớp đúng **hoặc tiền tố theo từng phần** (mục 2.3) |
| `httpMethod` | khớp đúng, không phân biệt hoa thường |
| `statementType` | thao tác có ít nhất một câu loại này |
| `path` | chứa trong path thật hoặc pattern |
| `table` | thao tác có câu lệnh nhắc tới bảng này  |
| `username`, `requestId` | khớp đúng |
| `minDurationMs` | tổng thời gian SQL ít nhất bấy nhiêu ms |
| `success` | `true` (mọi câu thành công) / `false` (có câu lỗi) |
| `text` | chứa trong SQL đẹp (gồm cả giá trị tham số), không phân biệt hoa thường và dấu tiếng Việt |

Lỗi:
- 1007 (401): thiếu token, hoặc identity từ chối token.
- 1006 (403): không phải ADMIN.
- 3002 (503): không gọi được identity.
- 3003 (404): không tìm thấy câu lệnh.
- 9998 (400): tham số sai.

## 6. Bảo mật

- **Đọc**: `AdminOnlyInterceptor` áp cho mọi đường dẫn trừ `/internal/**`. Interceptor chuyển nguyên header `Authorization` của người gọi tới `GET /identity/me`, nên mọi kiểm tra của identity đều được áp dụng: chữ ký, hết hạn, đã logout, tài khoản bị khóa, bắt đổi mật khẩu. Sau đó chỉ cho qua khi `role == ADMIN`. log-service không giữ khóa ký JWT.
- **Ghi**: dùng key chung `X-Ingest-Key` (biến môi trường `LOG_INGEST_KEY` hoặc `local-secrets.properties` ở thư mục gốc, không có giá trị mặc định). Phía identity đặt key này ở `app.query-log.ingest-key`.
- **Gateway** không bao giờ chuyển tiếp `/api/v1/*/internal/**` (`app.gateway.blocked-paths`, `BlockedPathsFilter`, trả 404 mã 2004). Các service gọi nhau trực tiếp trong mạng nội bộ. Khi triển khai, **chỉ mở cổng gateway**, không mở cổng 8090.
- **Giá trị nhạy cảm**: tham số có tên nằm trong `app.format.masked-params` (mặc định `password_hash`, `password`, `secret`) được thay bằng `***` **trước khi lưu**, cả trong SQL đẹp lẫn dòng `@queries`. Riêng SQL gốc chỉ có dấu `?` nên không chứa giá trị.
- Log có thể chứa dữ liệu cá nhân (tên, số điện thoại, …). Vì vậy chỉ ADMIN được đọc, và dữ liệu tự xóa sau `retention.days`. Thư mục `logs/` nằm trong `.gitignore` và `.dockerignore`: **không bao giờ đưa vào Git**. Ai mở được file trên máy chủ thì đọc được log, không qua kiểm tra ADMIN.

## 7. Cấu hình

log-service (`log-service/src/main/resources/application.yaml`):

| Khóa | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `server.port` | 8090 | |
| `app.storage.directory` | `${LOG_DIR:logs}` | thư mục chứa file; đường dẫn tương đối tính từ `log-service/`, kể cả khi chạy từ gốc repo (IntelliJ) |
| `app.storage.max-file-size` | 10MB | file đầy thì sang file mới |
| `app.storage.max-total-size` | 200MB | tổng dung lượng; vượt thì xóa file cũ nhất, dù chưa đủ `retention.days` |
| `app.ingest-key` | `${LOG_INGEST_KEY}` | key chung để ghi |
| `app.ingest-max-batch` | 1000 | số câu tối đa trong một lần gửi |
| `app.identity-me-uri` | `${IDENTITY_SERVICE_URL:http://localhost:8080}/identity/me` | dùng để kiểm tra ADMIN |
| `app.identity-timeout` | 5s | |
| `app.retention.days` | 3 | xóa file có lần ghi cuối cũ hơn số ngày này (giá trị ≤ 0 được hiểu là 3) |
| `app.retention.cron` | `0 0 * * * *` | lịch chạy job xóa, mặc định mỗi giờ một lần (`-` để tắt) |
| `app.format.max-value-length` | 300 | cắt giá trị dài trong SQL đẹp |
| `app.format.masked-params` | `password_hash`, `password`, `secret` | tên tham số bị che |

identity-service (`app.query-log.*`):

| Khóa | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `enabled` | `true` (main) / `false` (test) | bật hoặc tắt toàn bộ việc ghi |
| `service-name` | `identity-service` | tên module hiện ở màn hình |
| `endpoint` | `${LOG_SERVICE_URL:http://localhost:8090}/log/internal/queries` | |
| `ingest-key` | `${LOG_INGEST_KEY}` | phải trùng với log-service |
| `queue-capacity` | 2000 | số bản ghi chờ gửi; đầy thì bỏ bản ghi mới |
| `batch-size` | 50 | số bản ghi mỗi lô |
| `flush-interval` | 1s | khoảng thời gian giữa hai lần gửi |
| `max-param-length` | 2000 | cắt giá trị tham số dài hơn |
| `max-queries-per-request` | 500 | số câu tối đa giữ lại cho một bản ghi |
| `ignored-apis` | xem `application.yaml` | lời gọi tự động, không ghi |

Gateway: route `log-service` (`${LOG_SERVICE_URL:http://localhost:8090}`, `Path=/api/v1/log/**`, `StripPrefix=2`) và `app.gateway.blocked-paths`.

## 8. Lưu trữ

File text UTF-8 trong `log-service/logs/`, tên `queries-<ngày ghi>-<số thứ tự>.txt`, ví dụ `queries-2026-12-24-0001.txt`. Mở bằng Notepad hay bất kỳ trình soạn thảo nào. Mỗi thao tác là một bản ghi:

```
=== 2026-12-24 10:15:00.123 | GET /admin/classes | 200 | admin.classes.list | admin | queries: 1, 3 ms
@info {"id":1798118576139001,"occurredAt":"2026-12-24T03:15:00.123Z",...}
    SELECT
        id
    FROM classes
    WHERE closed = FALSE  --[closed]
@queries [{"sql":"select c1_0.id from classes c1_0 where c1_0.closed=?","params":[...],...}]
```

- Dòng `===` và phần SQL thụt vào là để người đọc (và cho bộ lọc `text`). `@info` và `@queries` là JSON để màn hình tìm kiếm và dựng lại chi tiết.
- **Chỉ dòng do service tự viết mới bắt đầu ở cột đầu tiên**; mọi dòng SQL đều thụt 4 ô, nên giá trị người dùng nhập có xuống dòng cũng không giả làm bản ghi được.
- `id` là thời gian ghi (mili giây × 1000) cộng thêm khi trùng: tăng dần, không trùng sau khi khởi động lại, và vẫn là số nguyên chính xác trong JavaScript.
- Bản ghi bị cắt ngang (mất điện, đầy ổ) thì bị bỏ qua khi đọc; lần ghi sau tự xuống dòng mới.
- Có thể xóa tay file, hoặc cả thư mục, khi service đang chạy.
- Chỉ chạy **một** log-service cho mỗi thư mục.

**Dung lượng:** `LogFiles.purge` chạy mỗi giờ và mỗi khi mở file mới. Nó xóa file có lần ghi cuối cũ hơn `retention.days`, rồi xóa file cũ nhất cho đến khi tổng không quá `max-total-size`. Tổng thực tế có thể vượt khoảng một file (đang ghi). Xóa file là ổ đĩa được trả chỗ ngay.

**Tốc độ:** đo ngày 2026-12-24 trên máy phát triển với 195 MB (70.000 thao tác, mỗi thao tác 3 câu), heap 300 MB: mỗi lần tìm mất 0,9–1,5 giây. Muốn nhanh hơn thì giảm `max-total-size`; tăng lên thì tìm chậm theo tỉ lệ.

## 9. Chạy và kiểm thử

- Chạy: `cd log-service && ./mvnw spring-boot:run` (cổng 8090; không cần MySQL). Thứ tự khi chạy cả hệ thống: identity-service, log-service, api-gateway, frontend. Nếu log-service chưa chạy thì identity vẫn chạy bình thường; các câu SQL trong thời gian đó bị bỏ, kèm một cảnh báo mỗi phút.
- IntelliJ: `pom.xml` ở gốc có module `log-service`. Run configuration của `LogServiceApplication` phải dùng module `log-service`.
- Test: `./mvnw test`, file ghi vào thư mục tạm, không cần identity:
  - `SqlAliasesTest`: thay alias bằng tên bảng.
  - `SqlFormatterTest`: dàn dòng, tên tham số, loại câu, bảng.
  - `ApiNamesTest`: quy ước tên.
  - `LogServiceTest`:
    - ghi log: key, gom nhiều câu vào một bản ghi, che giá trị, lô quá lớn;
    - tìm kiếm: tiền tố API, các bộ lọc kết hợp, facets, 404;
    - chỉ ADMIN: identity được giả bằng `HttpServer` của JDK;
    - file: định dạng, giá trị giả làm bản ghi, bản ghi ghi dở, giới hạn dung lượng, xóa file cũ.
- Phía identity: `QueryLogCaptureTest` bật capture với H2 riêng (`querylogtest`) và thay chỗ gửi đi bằng một list trong bộ nhớ. Test kiểm tra: một request là một bản ghi; không ghi lời gọi tự động, câu kiểm tra token và câu ngoài request.
- Phía gateway: `ApiGatewayTest.LogService` kiểm tra route `/api/v1/log/**` và việc chặn `/internal/**`.
