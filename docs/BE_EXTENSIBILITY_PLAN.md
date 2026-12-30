# Plan mở rộng BE Java (Me&Be)

Phạm vi: `BE/Project_MeBe`. Hiện trạng: Spring Boot 4.2.1, Java 17, khoảng 166 file Java, cấu trúc modular monolith theo 9 module (`auth`, `user`, `catalog`, `order`, `payment`, `voucher`, `wishlist`, `notification`, `shared`). Phase 0 và một phần Phase 1 đã xong, xem [REFACTOR_NOTES.md](../REFACTOR_NOTES.md).

Mục tiêu của plan: thêm tính năng mới (giỏ hàng, khuyến mãi, giao hàng, cổng thanh toán khác...) mà **không phải sửa chéo nhiều module**, chạy được nhiều instance, và có test làm lưới an toàn.

---

## 1. Hiện trạng: những gì đang cản việc mở rộng

| # | Vấn đề | Chỗ trong code | Hậu quả |
|---|---|---|---|
| 1 | Các module gọi thẳng class `impl` và repository của nhau | `OrderService` inject `UserService`, `ProductService`, `IProductRepository`, `IAddressRepository`, `IPaymentRepository` | Sửa `catalog` có thể làm hỏng `order`. Muốn tách service sau này thì không tách được. |
| 2 | Nghiệp vụ nằm trong controller | `OrderController` (dòng 83, 136) trừ tồn kho rồi tự cộng lại khi lỗi | Trừ kho và tạo đơn không nằm chung 1 transaction. Lỗi giữa chừng thì mất hàng hoặc bán quá số lượng. |
| 3 | Trừ kho kiểu đọc → trừ → ghi, không khoá | `ProductService.reduceProductQuantity` | 2 request cùng lúc có thể bán quá tồn kho. Item thứ 2 hết hàng thì item 1 đã bị trừ mà không rollback. |
| 4 | Tiền và trạng thái lấy từ client | `OrderRequest.totalAmount`, `item.price`, `paymentStatus` | Client tự đặt giá được. |
| 5 | Security gần như chỉ để trang trí | `CustomJwtFilter` set Authentication rỗng, không role; JWT không có `exp`; `"/product/**"`, `"/category/**"`, `"/voucher/**"` được `permitAll` cho **mọi HTTP method** | Ai không đăng nhập cũng tạo/xoá được sản phẩm, voucher. User thường gọi được API admin. |
| 6 | VNPay không kiểm tra chữ ký `vnp_SecureHash` | `VNPayService.handleVNPayResponse` | Giả mạo được kết quả thanh toán. |
| 7 | Việc phụ (gửi mail) chạy đồng bộ trong transaction | `OrderService.createOrder` → `sendMailService.createSendEmailVerifyOrder` | SMTP chậm hoặc lỗi thì đặt hàng chậm hoặc lỗi theo. |
| 8 | API không theo REST, kiểu trả về lẫn lộn | `/update_product={id}`, `/delete/product_id={id}`; endpoint trả `boolean`, `String`, `ResponseData`; tự `new ObjectMapper()` trong controller | FE khó dùng, khó sinh tài liệu và client tự động. |
| 9 | Validate đầu vào gần như không có | Cả project chỉ có 3 chỗ `@Valid` | Dữ liệu bẩn đi thẳng xuống DB. |
| 10 | `@Scheduled` chạy trên mọi instance | `ProductService`, `WishListService`, `CloudinaryService` | Chạy 2 instance thì job chạy 2 lần. |
| 11 | ~~Spring Boot 3.3 đã hết hỗ trợ~~ → đã lên 4.2.1 (B1) | `pom.xml` | Hết hạn hỗ trợ 31/12/2027. |
| 12 | Không có OpenAPI, Actuator, CI | `pom.xml`, `.github/` | Không có tài liệu API, health check hay build tự động. `docker-compose.yml` còn đường dẫn tuyệt đối của server (`/home/root/test_servere/...`). |
| 13 | Ánh xạ DTO bằng ModelMapper (reflection) và `java.util.Date` | 10 file dùng ModelMapper; `Order.createdAt` | Lỗi mapping chỉ lộ lúc chạy; xử lý thời gian dễ sai múi giờ. |

---

## 2. Tham khảo từ các project Spring trên GitHub

| Project | Học được gì cho Me&Be |
|---|---|
| [Spring Modulith](https://docs.spring.io/spring-modulith/reference/index.html) (dự án chính thức của Spring) | Kiểm tra ranh giới module bằng test (`ApplicationModules.verify()`), event giữa module có lưu bền (Event Publication Registry), sinh sơ đồ module tự động. Rất hợp với hướng modular monolith đang làm. |
| [sivaprasadreddy/spring-modular-monolith](https://awesome.ecosyste.ms/projects/github.com%2Fsivaprasadreddy%2Fspring-modular-monolith) | App e-commerce dùng Spring Modulith: cách chia module catalog/order/inventory, module nào lộ API cho module khác. |
| [ttulka/ddd-example-ecommerce](https://github.com/ttulka/ddd-example-ecommerce) | E-commerce theo DDD: module sales/order/billing/payment/shipping, nói chuyện với nhau qua event thay vì gọi trực tiếp. |
| [rbiedrawa/spring-hexagonal-architecture-poc](https://github.com/rbiedrawa/spring-hexagonal-architecture-poc) | Ports & adapters cho Order Service: tách domain khỏi JPA và web. |
| [spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic) | Chuẩn mực tối giản: cấu trúc package-by-feature, test, Actuator, Docker image bằng Buildpacks. |

Kết luận: với quy mô hiện tại (khoảng 8.000 dòng, 1 team), **modular monolith có ranh giới được kiểm tra + event nội bộ** cho lợi ích lớn nhất. Phase 5 (microservices) trong `REFACTOR_NOTES.md` chỉ nên làm khi có nhu cầu thật, ví dụ một module cần scale riêng hoặc deploy riêng. Ranh giới làm tốt ở các phase trước sẽ giúp việc tách sau này gần như chỉ còn là chuyển thư mục.

---

## 3. Plan theo giai đoạn

Thứ tự ưu tiên: **an toàn dữ liệu và bảo mật trước, kiến trúc sau, tính năng mới cuối**. Mỗi giai đoạn tách nhánh `refactor/...` từ `dev`, merge lại khi test xanh.

### Giai đoạn A: Đúng và an toàn (làm ngay)

Đây là các lỗ hổng sẽ bị khai thác ngay khi deploy public, cũng là phần còn dở của Phase 1 và Phase 2 cũ.

- [x] **A1. Đưa nghiệp vụ đặt hàng vào 1 use case có transaction.** Tạo `PlaceOrderService` (hoặc `OrderService.placeOrder`): kiểm tra kho, trừ kho, tạo đơn, tạo payment trong **một** `@Transactional`; controller chỉ gọi 1 hàm. Lỗi ở đâu thì rollback toàn bộ.
- [x] **A2. Trừ kho nguyên tử.** `UPDATE product SET quantity = quantity - :q WHERE product_id = :id AND quantity >= :q` và kiểm tra số dòng bị ảnh hưởng. Thêm `@Version` cho `Product` và `Order` (migration `V3__add_version.sql`), map `OptimisticLockException` → HTTP 409.
- [x] **A3. Server tự tính tiền.** Bỏ `totalAmount`, `price`, `paymentStatus` khỏi request; tính từ giá trong DB và voucher. Viết test cho voucher hết hạn, hết lượt, dưới mức tối thiểu.
- [ ] **A4. Security thật.** (đã xong phần OTP gắn email; còn refresh token, userId từ JWT)
  - Chuyển sang `spring-boot-starter-oauth2-resource-server` (`JwtDecoder`/`JwtEncoder` có sẵn) thay cho filter tự viết; JWT có `exp`, `roles`; thêm refresh token.
  - `permitAll` chỉ cho `GET` của catalog; tạo/sửa/xoá kiểm tra theo **permission**, không theo role: `@PreAuthorize("hasAuthority('product:create')")`. Lý do: để sau này admin tự cấu hình quyền trên giao diện, xem [mục 4](#4-phân-quyền-động-cấu-hình-trên-giao-diện-low-code).
  - Kiểm tra quyền sở hữu: user chỉ xem/huỷ đơn của chính mình (lấy `userId` từ token, không từ request).
  - Sửa `/user/signup` bị chặn; OTP lưu theo key `otp:{email}` có TTL và giới hạn số lần thử.
- [x] **A5. VNPay:** kiểm tra `vnp_SecureHash`; xử lý IPN idempotent, tức là gọi lại nhiều lần vẫn không cộng/trừ 2 lần (lưu `transactionReference` unique).
- [x] **A6. Validate:** `@Valid` + Bean Validation trên mọi request DTO. Lỗi trả trong envelope sẵn có (`data = {trường: lỗi}`) thay vì `ProblemDetail`, vì FE đọc mọi response qua envelope.

### Giai đoạn B: Nền tảng hạ tầng (song song được với A)

- [x] **B1. Nâng Spring Boot 3.3 → 3.5.16 → 4.2.1** (vẫn Java 17). Chi tiết ở REFACTOR_NOTES.
- [ ] **B2. Java 21 + virtual threads** (`spring.threads.virtual.enabled=true`): tăng thông lượng cho các request chờ I/O (DB, Cloudinary, SMTP) mà không phải đổi code.
- [x] **B3. OpenAPI:** (bật bằng `API_DOCS_ENABLED=true`) `springdoc-openapi`, có Swagger UI tại `/swagger-ui.html`. FE có thể sinh client TypeScript từ đó.
- [ ] **B4. Quan sát hệ thống:** (đã có health check và mã request trong log; còn metrics) Actuator (`/actuator/health`, `/actuator/prometheus`), Micrometer, log JSON có `traceId`. Health check dùng luôn cho Docker/K8s.
- [x] **B5. CI GitHub Actions:** build + unit test + integration test (Testcontainers) cho mỗi PR vào `dev`/`main`; build Docker image.
- [ ] **B6. Docker:** `docker-compose.yml` dùng đường dẫn tương đối; image build bằng `./mvnw spring-boot:build-image` hoặc Dockerfile multi-stage; profile `dev`/`prod` tách riêng.
- [ ] **B7. Code quality:** Spotless (format), Checkstyle hoặc PMD; JaCoCo đặt ngưỡng coverage cho `order`, `payment`.

### Giai đoạn C: Ranh giới module (cốt lõi của "dễ mở rộng")

- [x] **C1. Kiểm tra ranh giới module** bằng ArchUnit (`ArchitectureTest`). Phương án ban đầu: Spring Modulith và test `ApplicationModules.of(ProjectMeBeApplication.class).verify()`. Test này đỏ là biết ngay module nào đang chọc vào nội bộ module khác.
- [ ] **C2. Mỗi module lộ ra 1 API công khai** (ví dụ `catalog.CatalogApi` với `reserveStock`, `getProductSnapshot`), mọi thứ khác để `package-private` hoặc trong `internal`. `order` chỉ được gọi `CatalogApi`, không gọi `ProductService`/`IProductRepository`.
- [x] **C3. Bỏ inject class `impl`:** chỉ inject interface (`IUserService` thay cho `UserService`).
- [ ] **C4. Giao tiếp bằng event cho việc phụ:** `OrderPlaced`, `OrderCancelled`, `PaymentCompleted`, publish qua `ApplicationEventPublisher`. `notification` nghe bằng `@ApplicationModuleListener` (chạy sau commit, bất đồng bộ, lưu bền nên không mất event). Gửi mail ra khỏi luồng đặt hàng.
- [ ] **C5. Strategy cho phần hay thêm mới:**
  - `PaymentGateway` (interface) → `VnpayGateway`, `CodGateway`; sau này thêm MoMo, ZaloPay chỉ cần thêm 1 class.
  - `DiscountPolicy` → voucher %, voucher tiền, freeship.
  - `StorageService` (đã có `ICloudinaryService`) → đổi sang S3/MinIO không ảnh hưởng `catalog`.
- [ ] **C6. MapStruct thay ModelMapper:** lỗi mapping bị bắt lúc compile; `java.time.Instant`/`LocalDateTime` thay `java.util.Date`.
- [ ] **C7. REST hoá API** (giữ đường dẫn cũ một thời gian, đánh dấu `@Deprecated`):
  - `GET /api/v1/products?page=&size=&sort=&minPrice=&category=` (phân trang + `Specification`)
  - `POST /api/v1/products`, `PUT /api/v1/products/{id}`, `DELETE /api/v1/products/{id}`
  - Controller trả DTO hoặc `ResponseEntity<DTO>` nhất quán; bỏ `ResponseData` và `boolean`/`String` trả trần.

### Giai đoạn D: Chạy nhiều instance và hiệu năng

- [ ] **D1. ShedLock** cho các `@Scheduled` (dùng Redis hoặc bảng DB có sẵn) để mỗi job chỉ chạy 1 lần dù có nhiều instance.
- [ ] **D2. Cache:** `@Cacheable` trên Redis cho danh mục, chi tiết sản phẩm; xoá cache khi admin sửa.
- [x] **D3. Tắt `open-in-view`** sau khi mọi DTO được map trong service (đã chuẩn bị ở Phase 1).
- [x] **D4. Rate limit:** gắn `@RateLimit` lên API cần giới hạn (`/login`, `/forgot_password`, OTP, đăng ký, đặt hàng).
- [ ] **D5. Resilience4j** (timeout, retry, circuit breaker) cho Cloudinary, SMTP, VNPay.
- [x] **D6. Idempotency-Key** cho `POST /order/create_cod` và `/api/payment/create`: bấm 2 lần chỉ tạo 1 đơn / 1 link VNPay.

### Giai đoạn E: Tính năng có thể thêm (sau khi có ranh giới)

Mỗi tính năng là một module mới hoặc một strategy mới, không phải sửa sâu vào module cũ:

| Tính năng | Cách thêm |
|---|---|
| Giỏ hàng lưu server (`cart`) | Module mới, lưu Redis cho guest và DB cho member; checkout gọi `PlaceOrderService`. |
| Quản lý kho riêng (`inventory`) | Tách tồn kho khỏi `Product`; giữ hàng tạm (reservation) khi chờ thanh toán VNPay, hết hạn thì nhả. |
| Giao hàng (`shipping`) | Nghe `OrderConfirmed`, tích hợp GHN/GHTK qua interface `ShippingProvider`, webhook cập nhật trạng thái. |
| Trạng thái đơn có kiểm soát | State machine (enum + bảng chuyển trạng thái hợp lệ) thay cho `setStatus` tự do; lưu lịch sử trạng thái. |
| Thông báo realtime | WebSocket/SSE cho admin khi có đơn mới (nghe `OrderPlaced`). |
| Tìm kiếm sản phẩm | Full-text của SQL Server trước; Elasticsearch/OpenSearch khi dữ liệu lớn. |
| Audit log | Spring Data `@CreatedBy`/`@LastModifiedDate`, Hibernate Envers cho bảng giá và đơn hàng. |
| Báo cáo doanh thu | Endpoint thống kê dùng projection/native query, cache theo ngày. |
| Đăng nhập Google | Đã có `oauth2-client` và `/signingoogle`; hoàn thiện, cấp JWT nội bộ sau khi xác thực. |
| Đa ngôn ngữ thông báo lỗi | `MessageSource` + `ErrorCode` → key i18n. |

### Giai đoạn F (tuỳ chọn): Event ra ngoài và microservices

Chỉ làm khi thật cần: Spring Modulith externalize event → Kafka/RabbitMQ (outbox có sẵn), tách `notification` hoặc `payment` thành service riêng đầu tiên vì ít phụ thuộc nhất.

---

## 4. Phân quyền động, cấu hình trên giao diện (low-code)

Mục tiêu: admin tự tạo role (ví dụ "Kế toán", "Nhân viên kho", "CSKH chi nhánh Q1"), tick chọn quyền cho role, gán role cho user trên trang quản trị. Tất cả **không cần sửa code hay deploy lại**.

### 4.1 Hiện trạng

- `user.role` là 1 cột `VARCHAR(20)`, giá trị cố định bằng enum `UserRole` (admin/staff/member/guest). Mỗi user chỉ có 1 role.
- `CustomUserDetailService` trả về user **không có quyền nào**, còn JWT filter đặt Authentication rỗng.
- Chưa có chỗ nào kiểm tra quyền thật sự, nên chưa có code nào phải gỡ ra.

### 4.2 Nguyên tắc: code chỉ biết permission, role là dữ liệu

```
Code (cố định, theo từng endpoint)      Dữ liệu (admin sửa trên giao diện)
──────────────────────────────────      ──────────────────────────────────
product:create  product:update          Role "Nhân viên kho"
order:read:own  order:read:all     ◄──  = { product:update, inventory:adjust,
order:cancel    voucher:manage            order:read:all }
user:manage     report:view             gán cho user A, user B
```

- **Permission do code khai báo**, vì endpoint là code. Mỗi module có 1 file liệt kê quyền của nó, ví dụ `catalog/CatalogPermissions.java`: `PRODUCT_CREATE("product:create", "Tạo sản phẩm")`.
- **Role và việc gán quyền là dữ liệu trong DB**: tạo, sửa, xoá trên giao diện.
- Code **không bao giờ** kiểm tra `role == ADMIN`. Chỉ kiểm tra `hasAuthority('product:create')`. Hai chỗ đang so `UserRole.ADMIN` trong `UserService` (dòng 437, 454) sẽ chuyển sang kiểm tra permission.

### 4.3 Mô hình dữ liệu (migration mới, ví dụ `V4__iam.sql`)

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `permission` | `code` (PK, vd `order:read:all`), `module`, `description` | App **tự đồng bộ** lúc khởi động từ các file `*Permissions` trong code. Admin không tạo, chỉ chọn. |
| `role` | `id`, `code`, `name`, `is_system` | `is_system = 1` cho `SUPER_ADMIN`, `MEMBER`: không xoá được, tránh tự khoá mình khỏi hệ thống. |
| `role_permission` | `role_id`, `permission_code` | Admin tick chọn trên giao diện. |
| `user_role` | `user_id`, `role_id` | Một user có nhiều role. Thay cho cột `user.role`. |
| `permission_audit` | ai sửa, sửa gì, lúc nào | Bắt buộc với dữ liệu phân quyền. |

Migration chuyển dữ liệu cũ: tạo 4 role hệ thống từ 4 giá trị enum hiện tại, gán quyền tương đương với hành vi đang có, chép `user.role` sang `user_role`. Giữ cột cũ một thời gian rồi mới xoá.

### 4.4 Quyền theo phạm vi dữ liệu (không chỉ "được gọi API hay không")

Low-code thật sự thường cần cả **phạm vi**: nhân viên chỉ xem đơn của chi nhánh mình, khách chỉ xem đơn của chính mình.

- Đặt phạm vi vào tên quyền: `order:read:own` / `order:read:branch` / `order:read:all`.
- Kiểm tra bằng `PermissionEvaluator` tự viết: `@PreAuthorize("hasPermission(#orderId, 'Order', 'read')")`. Bên trong, evaluator xem user có `:all`, hay có `:own` và đơn đó là của user.
- Với danh sách thì lọc ngay ở query: `OrderSpecifications.visibleTo(currentUser)`. Không lọc trên RAM.

### 4.5 JWT và hiệu năng

- JWT **chỉ chứa `userId` và danh sách role**, không chứa toàn bộ permission. Token gọn, và admin đổi quyền của role thì có hiệu lực ngay.
- Mỗi request: đổi role → permission qua cache Redis (`perm:role:{id}`). Admin sửa role thì publish event `RolePermissionsChanged` để xoá cache.
- Cần thu hồi quyền ngay lập tức thì thêm `permVersion` vào user/JWT, lệch version thì bắt đăng nhập lại.

### 4.6 API cho trang quản trị và FE

| API | Dùng cho |
|---|---|
| `GET /api/v1/iam/permissions` (nhóm theo module) | Màn hình tick chọn quyền khi tạo/sửa role |
| `GET/POST/PUT/DELETE /api/v1/iam/roles` | CRUD role |
| `PUT /api/v1/iam/users/{id}/roles` | Gán role cho user |
| `GET /api/v1/me/permissions` | FE ẩn/hiện menu, nút bấm theo quyền của người đang đăng nhập. FE chỉ ẩn để dễ dùng, BE vẫn luôn kiểm tra. |

### 4.7 Vị trí trong kiến trúc

- Thêm module **`iam`** (identity & access management) trong modular monolith. Module này sở hữu các bảng trên, cache và API quản trị.
- Các module khác **không phụ thuộc** `iam`. Chúng chỉ dùng `@PreAuthorize` với chuỗi permission của chính mình, và đăng ký danh sách permission qua 1 interface chung `PermissionProvider` trong `shared`. Thêm module mới thì thêm 1 file permission, giao diện tự hiện quyền mới để admin tick.
- Sau này tách microservice: `iam` thành identity service phát JWT. Các service khác chỉ cần đọc role trong token và tra permission (cache), không phải đổi code.

### 4.8 Khi nào cần công cụ ngoài

| Nhu cầu | Lựa chọn |
|---|---|
| RBAC + phạm vi như trên | **Tự làm** (đủ cho Me&Be, ít phụ thuộc) |
| Điều kiện phức tạp do admin tự viết (giờ làm việc, giá trị đơn > 10 triệu phải duyệt...) | jCasbin (policy lưu DB) hoặc Open Policy Agent |
| Quan hệ phức tạp (chia sẻ theo nhóm, cửa hàng, cây tổ chức nhiều cấp) | OpenFGA / SpiceDB (mô hình kiểu Google Zanzibar) |
| Muốn có sẵn giao diện quản lý user, SSO, đăng nhập Google, 2FA | Keycloak làm identity provider, BE thành OAuth2 resource server |

Đề xuất: bắt đầu **tự làm RBAC + phạm vi**. Thiết kế "code chỉ biết permission" ở trên giúp sau này đổi sang Casbin hay Keycloak chỉ phải thay phần resolve quyền, controller và service giữ nguyên.

### 4.9 Việc cần làm (gộp vào giai đoạn A4 và C)

- [x] IAM1. Khai báo permission cho từng module + `PermissionProvider`; đồng bộ bảng `permission` lúc khởi động.
- [x] IAM2. Migration `role`, `role_permission`, `user_role`, `permission_audit`; chuyển dữ liệu từ `user.role`.
- [x] IAM3. `UserDetailsService` / JWT converter nạp authorities từ role → permission (có cache Redis).
- [x] IAM4. Gắn `@PreAuthorize` theo permission cho mọi endpoint ghi dữ liệu và endpoint admin; `PermissionEvaluator` cho quyền `:own`.
- [x] IAM5. API quản trị role/quyền + `GET /me/permissions`; audit log.
- [x] IAM6. Test: mỗi endpoint có ít nhất 1 test "có quyền → 2xx" và 1 test "không quyền → 403". Có thể sinh tự động từ danh sách permission.

---

## 5. Thứ tự đề xuất

```
A (đúng & an toàn) ──► C (ranh giới module) ──► D (nhiều instance) ──► E (tính năng)
B (nâng cấp, CI, OpenAPI) chạy song song với A
```

| Sprint | Việc | Kết quả kiểm chứng được |
|---|---|---|
| 1 | A1, A2, A3, B5 | Test đồng thời: 50 request mua 1 sản phẩm còn 10 → đúng 10 đơn thành công. CI xanh. |
| 2 | A4 + IAM1–IAM4, A5, A6 | Test security: guest gọi `POST /product` → 401; user không có `product:create` → 403; tạo role mới trên DB và gán quyền thì có hiệu lực ngay, không deploy lại; callback VNPay sai chữ ký → bị từ chối. |
| 3 | B1–B4 | Chạy trên Spring Boot mới; có Swagger UI và `/actuator/health`. |
| 4 | C1–C4, IAM5–IAM6 | `ApplicationModules.verify()` xanh; gửi mail không còn trong transaction đặt hàng. |
| 5 | C5–C7, D1–D3 | Thêm 1 cổng thanh toán giả lập chỉ bằng 1 class mới; API v1 có phân trang. |
| 6+ | E | Theo nhu cầu sản phẩm. |

## 6. Nguyên tắc khi làm

- Mỗi thay đổi đi kèm test; với lỗi đã biết, viết test tái hiện trước khi sửa.
- Đổi schema chỉ bằng migration mới `V3__`, `V4__`..., không sửa V1/V2.
- Giữ tương thích FE: thêm `/api/v1/...` song song, xoá đường dẫn cũ khi FE đã chuyển xong.
- Ghi tiến độ vào `REFACTOR_NOTES.md` như các phase trước.
