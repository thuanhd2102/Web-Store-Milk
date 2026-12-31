# Học Spring bằng dự án Me&Be

Mỗi mục là một khái niệm Spring, kèm file thật trong dự án để mở ra đọc. Đọc theo thứ tự, mỗi mục khoảng 20-30 phút.

**Chạy thử trong lúc đọc:** đặt `SHOW_SQL=true` và `API_DOCS_ENABLED=true` trong `backend/.env`, chạy app, mở <http://localhost:8080/swagger-ui.html>. Gọi `/login` lấy token, bấm **Authorize** rồi dán vào. Mỗi lần gọi API, nhìn log để thấy SQL và mã request.

## 1. Một request đi qua những đâu

```
Trình duyệt
  → RequestIdFilter          gắn mã request
  → CustomJwtFilter          đọc JWT, nạp quyền của user
  → Spring Security          URL này có cần đăng nhập không
  → RateLimitInterceptor     gọi quá nhanh thì 429
  → @PreAuthorize            có đủ quyền không
  → Controller               nhận dữ liệu, kiểm tra bằng @Valid
  → Service                  nghiệp vụ, trong transaction
  → Repository               SQL
  ← GlobalResponseAdvice     bọc kết quả vào {status, message, data}
  ← GlobalExceptionHandler   nếu có lỗi: đổi exception thành mã HTTP + thông báo
```

Lần theo với `GET /api/v1/orders`: [OrderController.java](../../backend/src/main/java/com/n3/mebe/order/controller/OrderController.java) → [OrderQueryService.java](../../backend/src/main/java/com/n3/mebe/order/service/impl/OrderQueryService.java) → [IOrderRepository.java](../../backend/src/main/java/com/n3/mebe/order/repository/IOrderRepository.java) → [OrderMapper.java](../../backend/src/main/java/com/n3/mebe/order/mapper/OrderMapper.java).

## 2. Bean và dependency injection

- Class có `@Service`, `@Component`, `@RestController` do Spring tạo **một lần** và đưa vào chỗ cần qua constructor. `@RequiredArgsConstructor` của Lombok sinh constructor cho các field `final`.
- Đọc [UserAccountService.java](../../backend/src/main/java/com/n3/mebe/user/service/impl/UserAccountService.java): chỉ khai báo *cần gì*, không `new`. Nhờ vậy [UserServiceAccountTest.java](../../backend/src/test/java/com/n3/mebe/user/service/impl/UserServiceAccountTest.java) thay repository bằng đồ giả được.
- `@Bean` dùng cho class không phải của mình: `PasswordEncoder` trong [CustomFilterSecurity.java](../../backend/src/main/java/com/n3/mebe/auth/security/CustomFilterSecurity.java), `Clock` trong [ClockConfig.java](../../backend/src/main/java/com/n3/mebe/shared/config/ClockConfig.java) (test đổi được "bây giờ").
- Spring gom mọi bean cùng interface thành `List`: [AccessGuard.java](../../backend/src/main/java/com/n3/mebe/shared/security/AccessGuard.java) nhận `List<OwnershipResolver>`. Thêm loại dữ liệu mới chỉ cần thêm một class, không sửa `AccessGuard`.

## 3. Cấu hình

- [application.properties](../../backend/src/main/resources/application.properties): `${TEN_BIEN:mặc_định}` lấy từ biến môi trường hoặc `.env`. Mật khẩu không bao giờ nằm trong git.
- Gom cấu hình thành object: [VNPayProperties.java](../../backend/src/main/java/com/n3/mebe/payment/config/VNPayProperties.java).

## 4. Controller, DTO và validate

- Request có quy tắc ngay trên field (`@NotBlank`, `@Size`): [PlaceOrderRequest.java](../../backend/src/main/java/com/n3/mebe/order/dto/request/PlaceOrderRequest.java), quy tắc dùng chung ở [Rules.java](../../backend/src/main/java/com/n3/mebe/shared/validation/Rules.java).
- **Không trả entity ra ngoài.** API đánh giá từng trả thẳng `Review`, JSON kéo theo cả `User` có hash mật khẩu. Giờ là [ReviewResponse.java](../../backend/src/main/java/com/n3/mebe/catalog/dto/response/ReviewResponse.java), và [ResponseSecretsTest.java](../../backend/src/test/java/com/n3/mebe/shared/dto/ResponseSecretsTest.java) chặn việc này tái diễn.
- **Không tin số tiền client gửi.** Request đặt hàng chỉ có id và số lượng; giá do [OrderPricingService.java](../../backend/src/main/java/com/n3/mebe/order/service/impl/OrderPricingService.java) tính.

## 5. Xử lý lỗi

- Service ném `new AppException(ErrorCode.X)`; mã HTTP và thông báo nằm ở [ErrorCode.java](../../backend/src/main/java/com/n3/mebe/shared/exception/ErrorCode.java).
- [GlobalExceptionHandler.java](../../backend/src/main/java/com/n3/mebe/shared/exception/GlobalExceptionHandler.java) đổi exception thành response ở một chỗ. Lỗi không lường trước thì client nhận câu chung chung, còn chi tiết nằm trong log.

## 6. JPA

- Quan hệ để `LAZY`: [Order.java](../../backend/src/main/java/com/n3/mebe/order/entity/Order.java). Cần dữ liệu liên quan thì lấy cùng lúc bằng `@EntityGraph` hoặc `JOIN FETCH` để tránh N+1. [RepositoryQueryTest.java](../../backend/src/test/java/com/n3/mebe/persistence/RepositoryQueryTest.java) đếm số câu SQL để chứng minh.
- `open-in-view=false`: ra khỏi service là hết session. Vì vậy map sang DTO **trong** service.
- `Instant` cho thời điểm, `LocalDate` cho ngày không có giờ (ngày sinh). "Hết ngày 19" phải tính theo giờ Việt Nam: `endOf` trong [VoucherService.java](../../backend/src/main/java/com/n3/mebe/voucher/service/impl/VoucherService.java).
- Schema do Flyway quản lý (`resources/db/migration`). File đã chạy thì không sửa, muốn đổi thì thêm file `V11__...sql`.

## 7. Transaction

- `@Transactional`: xong hết hoặc không có gì. Đọc `placeOrder` trong [OrderService.java](../../backend/src/main/java/com/n3/mebe/order/service/impl/OrderService.java): tính tiền, trừ kho, dùng voucher, tạo đơn, ghi thanh toán. Hỏng ở bước nào cũng quay lại từ đầu.
- Đặt `@Transactional(readOnly = true)` trên class, hàm ghi khai báo lại `@Transactional`: [UserService.java](../../backend/src/main/java/com/n3/mebe/user/service/impl/UserService.java).
- **Bẫy:** `@Transactional` chạy nhờ proxy bọc ngoài bean, nên hàm trong class tự gọi nhau thì annotation của hàm được gọi **không** có tác dụng.
- `Propagation.MANDATORY` trong [StockService.java](../../backend/src/main/java/com/n3/mebe/inventory/service/impl/StockService.java): bắt buộc người gọi đã mở transaction, quên là lỗi ngay thay vì trừ kho lửng lơ.

## 8. Nhiều người cùng lúc

- Đọc → trừ → ghi thì hai người mua món cuối đều thành công. Cách đúng là để DB kiểm tra ngay trong câu `UPDATE ... WHERE quantity >= :qty`: `reserveStock` trong [IProductRepository.java](../../backend/src/main/java/com/n3/mebe/catalog/repository/IProductRepository.java). Chứng minh ở [StockConcurrencyTest.java](../../backend/src/test/java/com/n3/mebe/persistence/StockConcurrencyTest.java).
- `@Version` (khoá lạc quan): hai admin cùng sửa một đơn thì người sau nhận 409.
- Bấm đặt hàng hai lần chỉ ra một đơn: [CodCheckoutService.java](../../backend/src/main/java/com/n3/mebe/order/service/impl/CodCheckoutService.java) cùng unique index trong DB.

## 9. Event: module nói chuyện mà không phụ thuộc nhau

| Kiểu | Dùng khi | Ví dụ |
|---|---|---|
| `@EventListener` | Hai việc phải cùng thành công hoặc cùng huỷ | Tạo sản phẩm → ghi tồn đầu: [ProductCreatedEvent.java](../../backend/src/main/java/com/n3/mebe/catalog/api/ProductCreatedEvent.java) |
| `@ApplicationModuleListener` (Spring Modulith) | Việc phụ: hỏng không được kéo việc chính hỏng theo, nhưng cũng không được mất | Có hàng trở lại → báo khách đang chờ: [BackInStockListener.java](../../backend/src/main/java/com/n3/mebe/wishlist/listener/BackInStockListener.java) |

**Event bền:** `@ApplicationModuleListener` = chạy sau khi commit + ở luồng khác + transaction riêng. Event được ghi vào bảng `EVENT_PUBLICATION` cùng transaction với việc chính, nên có đơn là có event. Dấu "đã xong" lại ghi cùng transaction với việc của listener, nên chạy lại không tạo mail thứ hai. Listener gọi ra ngoài (HTTP, SMTP) thì không được bảo đảm đó, phải tự chống trùng. [EventRetryJob.java](../../backend/src/main/java/com/n3/mebe/shared/event/EventRetryJob.java) chạy lại event lỗi, lần sau chờ lâu gấp đôi lần trước.

Cách thứ ba là **đảo chiều phụ thuộc**: [VoucherUsage.java](../../backend/src/main/java/com/n3/mebe/voucher/api/VoucherUsage.java) là câu hỏi do `voucher` đặt ra, `order` trả lời bằng [OrderVoucherUsage.java](../../backend/src/main/java/com/n3/mebe/order/service/impl/OrderVoucherUsage.java).

**Outbox:** gửi mail là gọi ra ngoài, không rollback được. [OrderPlacedMailListener.java](../../backend/src/main/java/com/n3/mebe/order/listener/OrderPlacedMailListener.java) chỉ *ghi* mail vào bảng `mail_outbox`, [MailOutboxDispatcher.java](../../backend/src/main/java/com/n3/mebe/notification/service/impl/MailOutboxDispatcher.java) gửi sau và tự thử lại. Đơn hàng có thì mail không thể mất, kể cả khi app chết giữa chừng.

**Job định kỳ:** `@Scheduled` chạy ở mọi instance. `@SchedulerLock` trong [ProductService.java](../../backend/src/main/java/com/n3/mebe/catalog/service/impl/ProductService.java) bảo đảm chỉ một nơi chạy, cấu hình ở [SchedulerConfig.java](../../backend/src/main/java/com/n3/mebe/shared/config/SchedulerConfig.java).

## 10. Security

- Đọc phần chú thích đầu [CustomFilterSecurity.java](../../backend/src/main/java/com/n3/mebe/auth/security/CustomFilterSecurity.java): URL quyết định *có cần đăng nhập*, `@PreAuthorize` quyết định *cần quyền gì*.
- JWT chỉ chứa user là ai. Quyền được nạp ở mỗi request từ [IamAuthorityService.java](../../backend/src/main/java/com/n3/mebe/iam/service/IamAuthorityService.java) (có cache), nên admin thu quyền là có hiệu lực ngay, không đợi token hết hạn.
- JWT không thu hồi được nên chỉ sống 30 phút. Hết hạn thì FE đổi bằng refresh token: dùng một lần, lưu dạng băm, nằm trong cookie HttpOnly. Đọc [RefreshTokenService.java](../../backend/src/main/java/com/n3/mebe/auth/service/RefreshTokenService.java) và [RefreshTokenServiceTest.java](../../backend/src/test/java/com/n3/mebe/auth/service/RefreshTokenServiceTest.java) để thấy cách phát hiện token bị đánh cắp.
- Code kiểm tra **permission**, không kiểm tra role. Chi tiết ở [IAM.md](IAM.md).

## 11. Test

| Loại | Chạy gì | Ví dụ |
|---|---|---|
| Unit (Mockito) | Một class, còn lại là đồ giả | [OrderServiceTest.java](../../backend/src/test/java/com/n3/mebe/order/service/impl/OrderServiceTest.java) |
| Web (`@WebMvcTest`) | Controller + security, không có DB | [SecurityWebTest.java](../../backend/src/test/java/com/n3/mebe/iam/web/SecurityWebTest.java) |
| JPA (`@DataJpaTest`) | Repository trên DB trong bộ nhớ | [RepositoryQueryTest.java](../../backend/src/test/java/com/n3/mebe/persistence/RepositoryQueryTest.java) |
| Tích hợp (Testcontainers) | Cả app với SQL Server thật trong Docker | [ProjectMeBeApplicationTests.java](../../backend/src/test/java/com/n3/mebe/ProjectMeBeApplicationTests.java) |
| Kiến trúc (ArchUnit) | Module nào được dùng module nào | [ArchitectureTest.java](../../backend/src/test/java/com/n3/mebe/ArchitectureTest.java) |

```powershell
./mvnw test
```

```powershell
./mvnw test "-DexcludedTestGroups=none"
```

Lệnh thứ hai chạy thêm test tích hợp, cần Docker đang mở.

## 12. Bài tập

1. **Dễ:** cho `GET /api/v1/vouchers` phân trang, làm theo `GET /api/v1/orders`.
2. **Dễ:** thêm trường "lý do hoàn" có giới hạn 200 ký tự vào API hoàn đơn, kèm test validate.
3. **Vừa:** trang danh mục đang tải mọi sản phẩm (`/api/v1/products/all`). Thêm lọc theo danh mục vào `GET /api/v1/products` rồi sửa trang đó.
4. **Vừa:** huỷ đơn thì trả lại lượt voucher. Nghĩ xem nên gọi thẳng `IVoucherService` hay dùng event, và vì sao.
5. **Khó:** thêm module `loyalty` cộng điểm khi đơn "Đã giao". Không sửa module `order` ngoài việc phát một event. `ArchitectureTest` sẽ cho biết bạn có đi đúng hướng không.
6. **Khó:** xoá `AND p.quantity >= :qty` trong `reserveStock`, chạy `StockConcurrencyTest`, giải thích vì sao đỏ, rồi trả lại như cũ.

## 13. Thêm một tính năng mới

1. Nằm trong module nào? Nếu là module mới, thêm một dòng vào bảng `ALLOWED` của `ArchitectureTest`.
2. Cần bảng hoặc cột mới: thêm migration.
3. Viết service có transaction rõ ràng, trả DTO.
4. Controller chỉ nhận, gọi service, trả về; gắn `@PreAuthorize` và khai báo quyền trong file `*Permissions`.
5. Viết test cho trường hợp hỏng trước, trường hợp thành công sau.

## Còn chưa đẹp

Đừng bắt chước những chỗ này: service trả `boolean` luôn đúng, `/api/v1/products/all` lấy hết dữ liệu, `refund` và `status` của đơn nhận mã đơn trong body thay vì trên đường dẫn. Đường dẫn kiểu `/order/oId={id}` chỉ còn để client cũ chạy được.
