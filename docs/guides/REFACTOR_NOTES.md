# Refactor Notes

Nhật ký refactor dự án Me&Be (BE: `backend`). Đọc file này để biết đã làm gì, không cần đọc lại code.

## Lộ trình

| Phase | Nội dung | Trạng thái |
|---|---|---|
| 0 | Dọn nền + modular monolith: secrets, constructor injection, enum, BigDecimal, Flyway, tests, đổi tên | ✅ Xong |
| 1 | Java core + JPA (entity, N+1, paging, Specification, @Version) | 🔄 Đang làm (branch `refactor/phase-1` từ `dev`) |
| 2 | Spring Security (JWT role/expiry, refresh token, @PreAuthorize, server tính giá) | ⏳ |
| 3 | Clean Architecture (package-by-feature, ports & adapters, modular monolith) | ⏳ |
| 4 | Event-driven (ApplicationEvent → Outbox → Kafka) | ⏳ |
| 5 | Microservices (identity, catalog, order, payment, notification, gateway, saga) | ⏳ |

## Môi trường build

- Branch: `refactor/phase-0` (tách từ `Kumo_clean_code`)
- `./mvnw` lỗi (CRLF trong `.mvn/wrapper/maven-wrapper.properties`). Dùng Maven cache:
  `/c/Users/vipha/.m2/wrapper/dists/apache-maven-3.9.6/834f1afe40575b70b4b2527f4b12df8e/bin/mvn`
- Code gốc KHÔNG compile được: `interceptor/RateLimitInterceptor.java` dòng 16.

## Git

- Commit/push bằng account `thuanhd2102` (repo-local user.name/email đã set). Commit message không có dòng `Co-Authored-By`.
- Nhánh: `dev` (đã gồm Phase 0), `refactor/phase-N` tách từ `dev` rồi merge lại vào `dev`.

## Lệnh hay dùng (chạy trong `backend`)

- Build: `./mvnw -DskipTests package` (hoặc Maven cache ở trên nếu không có mạng)
- Unit test: `./mvnw test`
- Cả integration test (cần Docker): `./mvnw test -DexcludedTestGroups=none`
- Chạy app: cần file `.env` (copy từ `.env.example`), rồi `./mvnw spring-boot:run`

## Phase 0 — Checklist

- [x] 0.1 Sửa lỗi compile `RateLimitInterceptor` (viết lại: Redis fixed-window 20 req/phút/IP, CHƯA đăng ký vào WebMvc)
- [x] 0.M Tái cấu trúc package → modular monolith (xem "Cấu trúc module" bên dưới)
- [x] 0.2 Sửa `pom.xml` (`maven.compiler.source=-17`→`17`); mvnw + wrapper.properties về LF, thêm `backend/.gitattributes` (mvnw giờ chạy được, chỉ cần mạng để tải Maven)
- [x] 0.3 Secrets → biến môi trường. `application.properties` dùng `${...}` + `spring.config.import=optional:file:.env[.properties]`. File `backend/.env` (git-ignored, đã tạo sẵn trên máy với giá trị cũ) + `.env.example`. VNPay → `payment/config/VNPayProperties` (record `@ConfigurationProperties("vnpay")`) + helper tĩnh `payment/util/VNPayUtils`. `RedisConfig` bỏ IP hardcode (dùng auto-config). Dockerfile/docker-compose bỏ mật khẩu cứng. ⚠️ Secrets cũ vẫn nằm trong lịch sử git → user cần đổi (rotate) mật khẩu Gmail, Cloudinary secret, JWT key, VNPay secret, DB password.
- [x] 0.4 Đổi tên sai chính tả: `iml`→`impl`, `IProductRespository`→`IProductRepository`, `AddressSerivce`→`AddressService`, `CloundinaryService`→`CloudinaryService`, `Config`→`VNPayUtils`, `genarateToken`→`generateToken`, xóa `ApiRespones` (không dùng)
- [x] 0.5 Field injection → constructor injection (`@RequiredArgsConstructor` + `private final`), 31 file. `lombok.config` copy `@Value` sang tham số constructor. `SendMailService` bỏ field trùng (`IUserRepository IUserRepository`)
- [x] 0.6 `jakarta.transaction.Transactional` → Spring `@Transactional`
- [x] 0.7 CORS global: `shared/config/CorsConfig` (bean `CorsConfigurationSource`, đọc `app.cors.allowed-origins`), xóa mọi `@CrossOrigin("*")`. `OrderController` URL cứng → `app.frontend-url`
- [x] 0.8 Status string → enum. Hạ tầng: `shared/enums/LabeledEnum` (label = giá trị DB/JSON cũ, `fromLabel` không phân biệt hoa thường, rỗng→null, sai→IllegalArgumentException) + `LabeledEnumConverter` (JPA). Mỗi enum có `@JsonValue`/`@JsonCreator` + nested `JpaConverter`, entity dùng `@Convert(converter = X.JpaConverter.class)`. `shared/config/WebConfig` cho @RequestParam nhận label. Enum: `catalog.entity.ProductStatus`, `order.entity.OrderStatus` (gồm "Đang giao" FE dùng), `payment.entity.PaymentStatus`, `payment.entity.PaymentMethod` (COD, VNPay, Online + `isOnline()`), `wishlist.entity.WishListStatus`, `user.entity.UserStatus`, `user.entity.UserRole` (admin/staff/member/guest). DTO đổi type tương ứng → JSON API giữ nguyên. GlobalExceptionHandler: JSON/enum sai → 400. Đổi biến `iProductRespository`→`productRepository`.
  - Sửa bug đi kèm: VNPay order trước đây không lưu transactionReference (FE gửi "VNPay", code chỉ check "Online"); `increaseProductQuantity` giờ set lại "Còn hàng"; `deleteProduct` giờ có save; `createUserForAdmin` điều kiện status bị đảo.
  - Nghi vấn giữ nguyên hành vi: `UserService.updateRoleForAdmin` chỉ đổi role khi user ĐANG là admin (có lẽ phải ngược lại) → xem ở Phase 2.
- [x] 0.9 Tiền `float` → `BigDecimal` (DB là DECIMAL(10,2)): Product, OrderDetail, Order, Payment, Voucher (cost/minimumApply/maxDiscount), WishList + mọi DTO tương ứng + filter giá min/max. VNPay: `totalAmount.multiply(100).longValue()`. `Voucher.quantity` vẫn float (không phải tiền). Lưu ý: BigDecimal mặc định null (float mặc định 0).
- [x] 0.10 Flyway (flyway-core + flyway-sqlserver 10.10). `src/main/resources/db/migration/V1__init_schema.sql` (10 bảng) + `V2__seed_data.sql` (dữ liệu mẫu), tách từ `MeBeTest.sql` (file gốc giữ lại để tham khảo). `baseline-on-migrate=true`, `baseline-version=2` → DB cũ bỏ qua V1/V2, DB trống chạy đủ. Thay đổi schema sau này: thêm `V3__...sql`, KHÔNG sửa V1/V2.
- [x] 0.11 Tests: 18 unit test (JUnit5 + Mockito + AssertJ) — `LabeledEnumTest`, `PaymentServiceTest` (có test hồi quy bug VNPay), `OrderServiceTest` (hủy đơn), `ProductServiceTest` (tồn kho), `JwtUtilHelperTest`. Integration test `ProjectMeBeApplicationTests` (Testcontainers SQL Server + Flyway, `@Tag("integration")`, profile `test` với `src/test/resources/application-test.properties`) — mặc định bị loại; CHƯA chạy được vì Docker Desktop chưa bật.

## Phase 1 — Checklist (JPA)

- [x] 1.1 Entity: `@Data` → `@Getter @Setter` (11 entity). Không override equals/hashCode (dùng identity mặc định).
- [x] 1.2 Mọi `@ManyToOne` → LAZY, bỏ EAGER ở User (3 list) và Order.orderDetails. `hibernate.default_batch_fetch_size=50`. `spring.jpa.open-in-view=true` khai báo rõ (mục tiêu sau: tắt). `@Transactional` cho job `ProductService.updateProductStatus`, `WishListService.updateWishListStatus`. User→orders/reviews bỏ cascade ALL (xóa user không xóa lịch sử đơn).
- [x] 1.3 DTO không chứa entity nữa: record `catalog/dto/response/ProductSummaryResponse` (thay `Product` trong ReviewResponse, OrderDetailsResponse, UserReviewResponse), `ProductSubCategoryResponse` (thay `SubCategory` trong ProductResponse, giữ field FE dùng: subCateId, name, slug, image, category.name), `VoucherResponse` thay `Voucher` trong OrderResponse/UserOrderResponse. ModelMapper skip `ProductResponse.subCategory`, map tay trong ProductMapper. `PUT /order/update/orId=`, `PUT /order/refund` trả `OrderResponse` (trước trả entity → đệ quy JSON). Sửa bug: updateOrder với guest tạo `new User()` chưa lưu; refund với code không tồn tại → NPE.
- [x] 1.4 N+1: `IOrderRepository.findAll` @EntityGraph(user, voucher); `findWithDetailsByUserId` JOIN FETCH (tracking trong UserService); `IReviewRepository` @EntityGraph(user, product) + ReviewService dùng UserMapper (không gọi getUserByIdResponse trong vòng lặp); `IProductRepository.findAll` @EntityGraph(subCategory.category); `IWishListRepository` findAll/findByUserUserId @EntityGraph; `UserMapper` dùng `user.getListAddress()/getOrders()` (batch fetch) thay vì query repo cho từng user. Test `persistence/RepositoryQueryTest` (@DataJpaTest + H2 MODE=MSSQLServer, Hibernate Statistics đếm số câu SQL) — 6 test pass, không cần Docker.
- [x] 1.5 Trừ tồn kho bằng UPDATE có điều kiện + @Transactional rollback cả danh sách (Sprint 1, xem bên dưới)
- [x] 1.6 `@Version` (Product, Order) + migration V3 + handler 409 (Sprint 1)
- [ ] 1.7 API phân trang + lọc bằng Specification cho product
- [ ] 1.8 Tests

## Sprint 1 (plan `docs/plans/BE_EXTENSIBILITY_PLAN.md`: A1, A2, A3, B5) — branch `refactor/sprint-1` từ `dev`

- [x] A1 Đặt hàng 1 transaction: `OrderService.placeOrder(PlaceOrderRequest, PaymentMethod, txnRef)` làm hết (chuẩn hoá item → tính giá → trừ kho → voucher → lưu đơn/chi tiết/payment) trong 1 `@Transactional`. Mail gửi SAU commit: `order/event/OrderPlacedEvent` + `notification/listener/OrderPlacedMailListener` (`@TransactionalEventListener(AFTER_COMMIT)`), lỗi mail chỉ log. Controller COD trả `TransactionStatusDTO` (data = orderCode). VNPay callback dùng Redis `getAndDelete` để không tạo đơn 2 lần.
- [x] A2 Trừ kho nguyên tử: `IProductRepository.reserveStock/releaseStock/markStatusWhenEmpty` (UPDATE có điều kiện `quantity >= :qty`, khoá theo thứ tự productId). `@Version` cho Product, Order + `V3__add_version.sql`. Optimistic lock → 409 `CONCURRENT_MODIFICATION`.
- [x] A3 Server tự tính tiền: request mới `PlaceOrderRequest`/`OrderItemRequest` (không còn totalAmount/price/status; FE gửi field cũ thì Jackson bỏ qua). `OrderPricingService` (giá = salePrice nếu > 0, không thì price; chặn SP ngừng bán). `VoucherService.quoteDiscount/applyForOrder` kiểm tra active → hạn (Clock inject) → lượt → mức tối thiểu → đã dùng; `consumeOne` trừ lượt nguyên tử. Error code mới 1034–1042.
- [x] B5 CI: `.github/workflows/be-ci.yml` (Java 17, `./mvnw verify -DexcludedTestGroups=none`, docker build).
- [x] Sửa kèm: `OrderController.frontendUrl` thành field `@Value` (Lombok không copy `@Value` vào constructor trên máy có dấu cách trong đường dẫn → app không khởi động được). `/user/signup` + luồng OTP khách mở `permitAll`.
- Tests: 53 unit test pass, gồm `StockConcurrencyTest` (50 người mua SP còn 10 → đúng 10 thành công), `VoucherServiceTest` (13), `OrderPricingServiceTest` (8). Đã chạy app thật trên SQL Server Docker: Flyway V1–V3 OK, đặt đơn COD đúng giá server, hết hàng thì rollback cả đơn.
- Chạy local trên máy Windows này: SQL Server Docker `mebe-sqlserver` (1433), Redis riêng `mebe-redis` (6380, `.env` REDIS_PORT=6380). Cần VM option `-Djdk.net.unixdomain.tmpdir=C:/Users/Public/jtmp` (TEMP có dấu cách làm Tomcat lỗi "Unable to establish loopback connection"). Testcontainers cần `-Dapi.version=1.44` với Docker Engine 29.
- Còn lại cho sprint sau: ~~A5 VNPay~~ (xong, xem mục "A5" bên dưới); A4 lấy userId từ JWT; hoàn tiền tay khi VNPay đã trả mà hết hàng; voucher seed FREESHIP "Fixed Amount" = 30 (có lẽ ý là 30.000đ); lỗi mail làm `/user/signup` trả 500 dù đã lưu user; FE gọi `PUT /user/signup_guest/{id}` nhưng BE là `POST /user/signup_guest`.
- Bản nâng cấp Boot 3.5.16 / Java 25 do tool VS Code appmod tạo đang nằm trong `git stash` ("appmod java-upgrade..."), chưa ráp.

## IAM — phân quyền động (plan mục 4: IAM1–IAM6) — branch `feature/iam` từ `refactor/sprint-1`

Hướng dẫn dùng và mở rộng: **`docs/guides/IAM.md`**. Tóm tắt:

- [x] IAM1 `shared/security`: `PermissionProvider`, `PermissionDefinition`, `AuthorityResolver`, `OwnershipResolver`, `AccessGuard` (bean `@access`), `CurrentUser`. Mỗi module 1 file quyền: `catalog/CatalogPermissions`, `order/OrderPermissions`, `user/UserPermissions`, `voucher/VoucherPermissions`, `iam/IamPermissions` (26 quyền). `PermissionSyncService` đồng bộ vào DB lúc khởi động (quyền bị xoá khỏi code → `is_active=0`).
- [x] IAM2 `V4__iam.sql`: `iam_permission`, `iam_role`, `iam_role_permission`, `iam_user_role`, `iam_audit` (FK + index). Seed 4 role hệ thống, chép `[user].[role]` sang `iam_user_role`. Bảng có tiền tố `iam_` (khác plan một chút: tránh trùng từ khoá, rõ module sở hữu).
- [x] IAM3 JWT có `uid` + `exp` (token cũ bị từ chối → đăng nhập lại 1 lần). `CustomJwtFilter` tra quyền qua `AuthorityResolver` (`IamAuthorityService`, cache Redis JSON `mebe:iam-access::{uid}`, xoá cache khi đổi role/quyền/trạng thái). User bị khoá → token mất hiệu lực ngay.
- [x] IAM4 `@PreAuthorize` theo permission cho mọi endpoint ghi dữ liệu + endpoint admin; `:own` qua `@access.can(...)` với `OwnershipResolver` cho order, order-code, review, address. Chặn đặt đơn/viết review/wishlist hộ người khác (userId trong request phải là chính mình). Security URL: chỉ `GET` catalog/voucher công khai (trước đây POST/DELETE sản phẩm, danh mục, voucher không cần đăng nhập!). 401/403 trả JSON.
- [x] IAM5 API `/api/v1/iam/**` (permissions, roles CRUD, users/{id}/roles, audit) + `GET /api/v1/me/permissions`. Chống leo thang đặc quyền (`PrivilegeGuard`), giữ ≥1 super admin, role hệ thống không xoá/đổi mã, optimistic lock role.
- [x] IAM6 Tests (104 unit test pass): `SecurityWebTest` (JWT thật → 401/403/200, đổi quyền có hiệu lực không cần token mới, method package-private vẫn bị chặn), `EndpointSecurityCoverageTest` (quyền gõ sai / endpoint ghi thiếu `@PreAuthorize` → đỏ), `RoleServiceTest`, `UserRoleServiceTest`, `IamAuthorityServiceTest`, `AccessGuardTest`, `PermissionCatalogTest`, `IamPersistenceTest` (JPQL + sync trên H2). Đã chạy app thật trên SQL Server: tạo role, gán, gỡ, leo thang bị chặn, đăng ký mới tự có MEMBER, audit đủ.
- Module user không phụ thuộc iam: phát `user/api/UserAccessChangedEvent` (CREATED, ROLE_CHANGED, STATUS_CHANGED, DELETED), `iam/listener/UserAccessEventListener` xử lý trong cùng transaction. `UserService.updateRoleForAdmin` bỏ điều kiện ngược (chỉ đổi khi user đang là admin).
- `ErrorCode` có thêm HTTP status riêng (mặc định 400): 401/403/404/409 cho lỗi phân quyền; `CONCURRENT_MODIFICATION` → 409. `GlobalExceptionHandler` map `AccessDeniedException` (trước đây rơi vào handler RuntimeException → 500). `server.error.include-stacktrace=never`.
- Sửa kèm: đăng nhập sai username trước đây NPE → 500, giờ trả "sai tên đăng nhập hoặc mật khẩu".
- Lưu ý dev: DevTools tự restart app khi `mvnw compile/test` ghi `target/classes` → Flyway có thể áp migration đang viết dở. Khi sửa migration chưa commit, tắt app trước. `TaskStop` không giết được JVM con của `spring-boot:run` → kiểm tra cổng 8080 và dừng theo PID.
- Còn lại: FE chưa dùng `/api/v1/me/permissions` và chưa có trang quản trị phân quyền; endpoint GET `check_email`, `check_email_guest`, `/wishlist/productId=` vẫn chỉ cần đăng nhập; OTP chưa gắn email (A4); refresh token (A4).

## A6 — Kiểm tra dữ liệu đầu vào — branch `feature/input-validation`

- Mọi `@RequestBody` có `@Valid` (`RequestRulesTest` chặn quên). Quy tắc dùng chung ở `shared/validation/Rules`; phần JSON trong request multipart đọc qua `JsonPart`.
- Dữ liệu sai: 400, `message` = các lỗi gộp lại, `data` = `{trường: lỗi}`. FE lấy bằng `errorMessage(err)` / `fieldErrors(err)`.
- Sửa user: bỏ trống email = giữ nguyên; email/số điện thoại trùng người khác báo lỗi rõ (trước là 500).
- Sửa địa chỉ, tiểu danh mục, voucher mà giữ nguyên tên/mã không còn bị báo "đã tồn tại" (so nhầm với chính nó).
- Lưu sản phẩm thất bại (vd. lỗi tải ảnh) trả 500 kèm thông báo; trước đây trả 200 nên FE báo thành công.

## Không lộ mật khẩu người dùng — branch `fix/user-password-leak`

- Bỏ `password` (bcrypt) khỏi response của user, đơn hàng và wishlist. `ResponseSecretsTest` chặn thêm lại.
- `PUT /user/update_admin`: bỏ trống mật khẩu = giữ nguyên. Form FE để trống ô mật khẩu.
- Đổi email/mật khẩu người khác phải có mọi quyền của họ (`docs/guides/IAM.md` mục 5). Trước đây ai có `user:update:all` cũng đặt lại được mật khẩu super admin.

## Trang admin phân quyền — branch `feature/iam-admin-ui`

- FE: trang `/admin/role` (tạo/sửa/xoá vai trò, chọn quyền, nhật ký), gán vai trò ở `/admin/user`, menu và trang admin ẩn/hiện theo quyền. Cách mở rộng: `docs/guides/IAM.md` mục 6.
- Bỏ ô "Ủy quyền" trong form sửa người dùng: nó đổi cột cũ `[user].[role]` và ghi đè mọi vai trò đã gán. Vai trò giờ chỉ gán qua module iam.
- BE: `GET /api/v1/iam/users/roles?ids=`. Khoá/xoá user kiểm tra vai trò thật trong iam: chỉ super admin đụng được super admin, và luôn còn ít nhất một người (trước chỉ nhìn cột cũ).

## FE khớp với response của BE — branch `fix/fe-response-envelope`

- BE bọc mọi kết quả trong `{status, message, data, pageSize, currentPage}`. FE bóc lớp này **một chỗ** ở `service/config.js`: các trang đọc thẳng `res.data`, thông báo lỗi ở `error.response.data.msg`. Gọi API luôn qua `https`, không dùng `axios` trực tiếp.
- Token gắn vào từng request (trước đây luôn gửi `Bearer undefined`). Token hết hạn/hỏng → 401 → xoá phiên, về `/signin`.
- `POST /login`: đúng trả `data: {token, role}` (trước là chuỗi token, mất role); sai trả 401. FE gửi mật khẩu trong body, không còn trên URL.
- Đổi mật khẩu với mật khẩu cũ sai trả 400 (trước là 200 nên FE báo thành công). Đăng ký không còn báo lỗi 500 khi gửi mail chào mừng thất bại.
- URL của BE đổi được bằng `REACT_APP_API_URL` lúc build FE.

## D4 — Rate limit — branch `feature/rate-limit`

- Gắn `@RateLimit(name, max, windowSeconds)` lên method controller là có giới hạn theo IP; quá thì 429 dạng JSON kèm `Retry-After`.
- Hạn mức: login 10/phút; quên mật khẩu 5/10 phút; gửi OTP 5/10 phút; nhập OTP 20/phút; đăng ký 10/10 phút; đặt hàng (COD + VNPay) 20/phút.
- Redis chết thì cho qua. Deploy sau nginx/proxy **phải** đặt `FORWARD_HEADERS_STRATEGY=native`, nếu không mọi khách bị tính chung một IP.

## A4 (một phần) — OTP gắn với email — branch `fix/otp-email-bound`

- `OtpService`: khoá Redis theo email (`otp:code:{email}`), sống 5 phút, sai quá 5 lần thì phải xin mã mới, mỗi email xin 1 mã/phút. Trước đây khoá là chính mã OTP nên nhập trúng mã của bất kỳ ai cũng qua.
- `POST /user/check_otp` cần thêm `email`. `GET /user/check_email_guest` và `POST /user/signup_guest` chỉ chạy khi email vừa xác minh OTP (trong 15 phút); `signup_guest` giờ có lưu email.
- `GET /user/check_email` cần quyền `user:read:all` (trước đây ai đăng nhập cũng tra được thông tin người khác).
- Quên mật khẩu: mật khẩu tạm 10 số, Redis chỉ đánh dấu còn hạn theo userId (`password:reset:{id}`), không lưu mật khẩu. OTP/mật khẩu tạm sinh bằng `SecureRandom`.
- Còn lại của A4: refresh token, lấy userId từ JWT, mật khẩu tạm hết hạn vẫn đăng nhập được (chỉ không đổi mật khẩu được).

## Khách vãng lai đặt hàng — branch `fix/guest-checkout`

- `POST /order/create_cod` và `/api/payment/create` bị chặn 401 ở tầng URL dù `@PreAuthorize` cho phép guest → đã mở. Chưa đăng nhập mà gửi `userId` vẫn 401.
- Đơn vãng lai bắt buộc họ tên, email, số điện thoại 10–11 số (`INVALID_GUEST_INFO`).

## D6 — Chống bấm đặt hàng 2 lần — branch `feature/order-idempotency`

- FE gửi header `Idempotency-Key` (`service/checkoutKey.js`), giữ nguyên khoá khi bấm lại hoặc tải lại trang. Client không gửi khoá vẫn đặt được như cũ (không chống trùng).
- COD: `CodCheckoutService`; unique index `UX_order_idempotency_key` (V6) quyết định ai thắng khi 2 request tới cùng lúc, request thua rollback (không trừ kho 2 lần) và nhận lại đơn đã có.
- VNPay: link đã tạo lưu Redis `vnpay:link:{hash}` 15 phút (bằng hạn của link); bấm lại nhận đúng link cũ.
- Cùng khoá nhưng nội dung đơn khác → 409 (`IDEMPOTENCY_KEY_REUSED`). DB chỉ lưu SHA-256 của khoá, có gắn userId.

## A5 — VNPay an toàn — branch `fix/vnpay-security`

- [x] Chữ ký: `VNPayService.verify` tính lại HMAC-SHA512 trên các tham số `vnp_*`, so sánh thời gian cố định, kiểm tra cả `vnp_TmnCode`. Sai thì không đọc tham số nào. "Đã trả tiền" = `vnp_ResponseCode` VÀ `vnp_TransactionStatus` đều `00`.
- [x] Chống tráo đơn: đơn chờ lưu Redis theo `vnp_TxnRef` (`vnpay:pending:{txnRef}`, 2 giờ). Bỏ `orderRequestId` trên URL vì tham số này không được ký (trả tiền đơn rẻ rồi đổi sang đơn đắt được).
- [x] Số tiền: `vnp_Amount` phải bằng số tiền lúc tạo link; `placeOrder` tính lại tổng và so với số tiền đã trả (`PAYMENT_AMOUNT_MISMATCH`).
- [x] Chống trùng: `V5__payment_gateway_txn_ref.sql` thêm `payment.gateway_txn_ref` + unique index có điều kiện. `transaction_reference` giờ lưu `vnp_TransactionNo` (mã của VNPay, dùng khi hoàn tiền).
- [x] IPN mới: `GET /api/payment/vnpay_ipn`, trả `{RspCode, Message}` (00, 01, 02, 04, 97, 99). URL quay về và IPN dùng chung `VNPayCheckoutService.confirm`.
- [x] `/order/create_vnpay` mở công khai (GET): VNPay chuyển trình duyệt về không có JWT nên trước đây luôn bị 401.
- Khách đã trả tiền mà không tạo được đơn (hết hàng, đổi giá): log ERROR `CẦN HOÀN TIỀN VNPay` kèm mã giao dịch và số tiền, không tự tạo lại đơn. Chưa có màn hình/bảng theo dõi hoàn tiền.
- Khi deploy: khai báo URL IPN trong trang quản trị merchant VNPay (phải là HTTPS công khai; localhost thì VNPay không gọi được, lúc đó chỉ có URL quay về).
- Phát hiện, chưa sửa: khách vãng lai không đặt được hàng vì `/order/create_cod` và `/api/payment/create` bắt đăng nhập ở tầng URL, dù `@PreAuthorize` cho phép `guest`.

## Cấu trúc module (sau bước 0.M)

Gốc: `backend/src/main/java/com/n3/mebe/`. Mỗi module có `controller / service / service.impl / repository / entity / dto.request / dto.response / mapper`.

Bảng module và chiều phụ thuộc: [docs/plans/CORE_PLAN.md](../plans/CORE_PLAN.md) mục 2, `ArchitectureTest` kiểm tra tự động. Học code theo thứ tự: [docs/guides/LEARN_SPRING.md](LEARN_SPRING.md).

## Spring Boot 4.2 (B1)

- Đi qua 3.5.16 trước rồi lên 4.2.1, Java giữ 17. mssql-jdbc, Jackson do Spring Boot quản lý phiên bản.
- **Jackson 3:** import `tools.jackson.*`, riêng annotation vẫn là `com.fasterxml.jackson.annotation`. Bật `spring.jackson.use-jackson2-defaults=true` vì FE có thể gửi `null`/chuỗi rỗng cho trường kiểu số.
- **Tên trường:** đừng đặt field bắt đầu bằng 2 chữ hoa (`URL`). Jackson 2 trả `url`, Jackson 3 trả `URL`, FE sẽ không đọc được. `PaymentResponse.url` đã đổi và có test giữ tên.
- Bỏ `RedisConfig` (không ai dùng) và dialect Thymeleaf Security (không template nào dùng).
- Testcontainers 2: `testcontainers-mssqlserver`, class ở `org.testcontainers.mssqlserver`.

## Nhiều cửa hàng và kho (V7)

- Tóm tắt ở `docs/plans/POS_PLAN.md` mục 0. Đổi tồn ở đâu cũng phải gọi `StockApi` hoặc `StockLedger.post`, không sửa thẳng `product.quantity`.
- Thứ tự khoá: kho online → kho đang ghi → product → stock_level, productId tăng dần.
- V7 cấp 4 quyền kho cho mọi role đang có `product:update`, vì trước đây họ sửa được số lượng.
- Mail báo có hàng gửi khi tồn online từ 0 lên; mail lỗi thì yêu cầu vẫn ở "Chờ thông báo".

## Dọn lõi

- Mọi đường huỷ hoặc hoàn đơn đi qua `OrderService.close` để hàng luôn về kho. Đơn đã giao, đã huỷ, đã hoàn thì không đổi trạng thái được nữa.
- Mapper viết tay, không còn ModelMapper. `open-in-view` tắt: map sang DTO trong service.
- FE và BE phải deploy cùng lúc: FE chỉ gọi `/api/v1/...`. Đường dẫn cũ vẫn chạy, không thêm mới.
- Đăng nhập: JWT 30 phút, refresh token trong cookie `mebe_refresh`. Chạy HTTPS thì đặt `COOKIE_SECURE=true`. FE và BE phải cùng site (khác cổng hoặc subdomain thì được), nếu không trình duyệt không gửi cookie.
- Event cho listener chạy sau commit nằm trong `EVENT_PUBLICATION` (V13), lưu tên class của event và listener: đổi tên hay chuyển gói thì event chưa xong không chạy lại được, phải để xử lý hết trước. Event `ABANDONED` (lỗi 10 lần) muốn chạy lại: `UPDATE EVENT_PUBLICATION SET STATUS='FAILED', COMPLETION_DATE=NULL, COMPLETION_ATTEMPTS=1 WHERE ID=...`.
- Mail đơn hàng, chào mừng, báo có hàng đi qua `mail_outbox`. Mail `FAILED` muốn gửi lại: đặt `status='PENDING', attempts=0`.
- Job mới có `@Scheduled` phải kèm `@SchedulerLock`.
- `Instant` ghi xuống DB theo múi giờ của JVM. Đừng đổi TZ của server đang có dữ liệu.
- Job xoá ảnh Cloudinary đã bỏ. Ảnh cũ không dùng nữa sẽ nằm lại trên Cloudinary.

## Vấn đề phát hiện (để xử lý ở phase sau)

- **Phase 2 / Security:**
  - ~~`CustomJwtFilter` set Authentication rỗng; JWT không có `exp`~~ → đã sửa ở IAM (xem trên).
  - ~~`/user/signup` bị chặn~~ → đã sửa (permit POST signup, signup_guest, send_otp_mail, check_otp).
  - ~~`VNPayService` không kiểm tra chữ ký `vnp_SecureHash`~~ → đã sửa ở A5.
  - ~~Giá/tổng tiền đơn hàng lấy từ client~~ → Sprint 1: server tự tính.
  - ~~OTP/mật khẩu tạm lưu Redis với key = chính giá trị OTP (`OTP:123456`) → không gắn với email/user.~~ → đã sửa.
  - `@CrossOrigin("*")` ở mọi controller.
- **Phase 1 / JPA:** `@Data` trên entity có quan hệ 2 chiều; `User` EAGER 3 collection; `Order` EAGER orderDetails; N+1 trong ReviewService/UserService; `deleteProduct` set status nhưng không save.

## Việc tiếp theo (gợi ý)

1. Bật Docker, chạy `./mvnw test -DexcludedTestGroups=none` để kiểm tra Flyway trên SQL Server thật.
2. User tự đổi (rotate) các secret đã lộ trong lịch sử git.
3. Phase 1 (JPA) hoặc Phase 2 (Security — nhiều lỗ hổng nghiêm trọng, xem mục "Vấn đề phát hiện").

## Nhật ký chi tiết

- `3058ede` fix: RateLimitInterceptor compile được + tạo file notes.
- `b0d7479` refactor: tái cấu trúc package-by-module. `mvn compile` OK.
- `f536c47` chore: secrets→env, constructor injection, CORS global, Spring @Transactional, pom/mvnw fix.
- `e77a193` refactor: status/role/type → enum (0.8).
- `d53a70f` refactor: float → BigDecimal (0.9).
- (commit tiếp) Flyway + tests (0.10, 0.11). Phase 0 xong.
