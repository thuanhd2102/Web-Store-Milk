package com.n3.mebe;

import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.OrderUserCreateRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService;
import com.n3.mebe.payment.api.PendingPayment;
import com.n3.mebe.payment.api.VNPayCallback;
import com.n3.mebe.payment.api.PaymentApi;
import com.n3.mebe.payment.service.VNPayService;
import org.mockito.Mockito;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.mssqlserver.MSSQLServerContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Khởi động toàn bộ ứng dụng với SQL Server thật (Docker) và chạy Flyway migration.
 * Cần Docker đang chạy. Lệnh: mvn test -DexcludedTestGroups=none
 */
@Tag("integration")
@Testcontainers
@ActiveProfiles("test")
@SpringBootTest(classes = ProjectMeBeApplication.class)
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class ProjectMeBeApplicationTests {

    @Container
    @ServiceConnection
    static MSSQLServerContainer sqlServer =
            new MSSQLServerContainer("mcr.microsoft.com/mssql/server:2019-latest").acceptLicense();

    @Container
    @ServiceConnection(name = "redis")
    static org.testcontainers.containers.GenericContainer<?> redisServer =
            new org.testcontainers.containers.GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired
    private com.n3.mebe.auth.service.impl.OtpService otpService;

    /** Khách vãng lai bấm thanh toán VNPay 2 lần, qua HTTP với Redis thật: cùng một link. */
    @Test
    void guestVnpayDoubleClick_getsSameLink() throws Exception {
        int productId = jdbcTemplate.queryForObject(
                "SELECT TOP 1 product_id FROM product WHERE quantity >= 2 AND price > 0 ORDER BY product_id", Integer.class);

        String first = pay(productId, 1, 200);
        assertThat(first).contains("vnp_SecureHash");
        assertThat(pay(productId, 1, 200)).isEqualTo(first);
        pay(productId, 2, 409);
    }

    private String pay(int productId, int quantity, int expectedStatus) throws Exception {
        String body = """
                {"guest":{"firstName":"A","lastName":"B","email":"a@b.vn","phoneNumber":"0900000000"},
                 "shipAddress":"1 Lê Lợi","item":[{"productId":%d,"quantity":%d}]}""".formatted(productId, quantity);
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/payment/create")
                        .header("Idempotency-Key", "it-vnpay-key").contentType("application/json").content(body))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void otp_onRealRedis_isSingleUse_andLocksAfterWrongGuesses() {
        String otp = otpService.issue("it@mail.com");
        otpService.verify("it@mail.com", otp);
        otpService.requireVerified("it@mail.com");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> otpService.verify("it@mail.com", otp));

        String locked = otpService.issue("it2@mail.com");
        for (int i = 0; i < 5; i++) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> otpService.verify("it2@mail.com", "sai"));
        }
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> otpService.verify("it2@mail.com", locked));
    }

    @Test
    void login_isRateLimited_onRealRedis() throws Exception {
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 21; i++) { // hạn mức 10/phút; 21 lần thì dù rơi vào lúc chuyển phút vẫn phải bị chặn
            statuses.add(mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                    .param("username", "khong-ton-tai").param("password", "x")).andReturn().getResponse().getStatus());
        }
        assertThat(statuses.get(0)).isEqualTo(401);
        assertThat(statuses).contains(429);
    }

    @Test
    void contextLoads_andFlywayCreatesSchemaWithSeedData() {
        Integer categories = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM category", Integer.class);
        Integer products = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM product", Integer.class);

        assertThat(categories).isEqualTo(3);
        assertThat(products).isPositive();
    }

    /** V11 trên đơn có sẵn: lấy được tên hàng; tiền của đơn mẫu không khớp các dòng nên để trống, không bịa. */
    @Test
    void orderSnapshotMigration_backfillsOldOrders() {
        Map<String, Object> line = jdbcTemplate.queryForMap("""
                SELECT d.product_name, p.[name] FROM order_detail d
                JOIN [order] o ON o.order_id = d.order_id JOIN product p ON p.product_id = d.product_id
                WHERE o.order_code = 'ORD002'""");
        assertThat(line.get("product_name")).isEqualTo(line.get("name"));
        assertThat(jdbcTemplate.queryForMap("SELECT subtotal, discount_amount, shipping_fee FROM [order] WHERE order_code = 'ORD002'")
                .values()).containsOnlyNulls();
    }

    @Autowired
    private com.n3.mebe.inventory.api.StockApi stockService;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void reserveAndReleaseStock_runOnSqlServer_andBumpVersion() {
        Map<String, Object> before = jdbcTemplate.queryForMap(
                "SELECT TOP 1 product_id, quantity, [version] FROM product WHERE quantity >= 2 ORDER BY product_id");
        int id = ((Number) before.get("product_id")).intValue();
        int quantity = ((Number) before.get("quantity")).intValue();
        long version = ((Number) before.get("version")).longValue();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(id, 2), "IT"));
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, id))
                .isEqualTo(quantity - 2);
        assertThat(jdbcTemplate.queryForObject("SELECT [version] FROM product WHERE product_id = ?", Long.class, id))
                .isGreaterThan(version);

        tx.executeWithoutResult(s -> stockService.returnSale(null, Map.of(id, 2), "IT"));
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, id))
                .isEqualTo(quantity);
    }

    @Autowired
    private IOrderService orderService;
    @Autowired
    private PaymentApi paymentService;

    /** URL quay về + IPN tới cùng lúc trên SQL Server thật (khoá, unique index có điều kiện của V5). */
    @Test
    void vnpayCallbacksInParallel_createOneOrder_onSqlServer() throws Exception {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT TOP 1 product_id, quantity FROM product WHERE quantity >= 2 AND price > 0 ORDER BY product_id DESC");
        int productId = ((Number) row.get("product_id")).intValue();
        int quantity = ((Number) row.get("quantity")).intValue();
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setGuest(new OrderUserCreateRequest());
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(productId, 1)));
        BigDecimal amount = pricingService.quote(request, null).total();

        VNPayService vnPay = Mockito.mock(VNPayService.class);
        Mockito.when(vnPay.verify(Mockito.any())).thenReturn(Optional.of(new VNPayCallback("IT-REF", "IT-TXN", amount, true, "00")));
        Mockito.when(vnPay.findPending("IT-REF", PlaceOrderRequest.class)).thenReturn(Optional.of(new PendingPayment<>(request, amount, null)));
        VNPayCheckoutService checkout = new VNPayCheckoutService(vnPay, orderService, paymentService);

        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<VNPayCheckoutService.Status> statuses = new ArrayList<>();
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<VNPayCheckoutService.Status>> futures = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return checkout.confirm(Map.of()).status();
                }));
            }
            start.countDown();
            for (var future : futures) statuses.add(future.get(60, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(statuses).containsOnlyOnce(VNPayCheckoutService.Status.CONFIRMED)
                .containsOnly(VNPayCheckoutService.Status.CONFIRMED, VNPayCheckoutService.Status.ALREADY_CONFIRMED);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM payment WHERE gateway_txn_ref = 'IT-REF'", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, productId))
                .isEqualTo(quantity - 1);
        // COD và đơn cũ để NULL: nhiều dòng NULL không đụng unique index
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM payment WHERE gateway_txn_ref IS NULL", Integer.class)).isGreaterThan(1);
    }

    @Autowired
    private com.n3.mebe.order.service.impl.CodCheckoutService codCheckout;

    /** Bấm đặt COD nhiều lần cùng lúc trên SQL Server thật (unique index có điều kiện của V6). */
    @Test
    void codDoubleClickInParallel_createsOneOrder_onSqlServer() throws Exception {
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT TOP 1 product_id, quantity FROM product WHERE quantity >= 2 AND price > 0 ORDER BY product_id");
        int productId = ((Number) row.get("product_id")).intValue();
        int quantity = ((Number) row.get("quantity")).intValue();
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setGuest(new OrderUserCreateRequest());
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(productId, 1)));

        ExecutorService pool = Executors.newFixedThreadPool(6);
        java.util.Set<String> codes = new java.util.HashSet<>();
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return codCheckout.place(request, "it-checkout-key").getOrderCode();
                }));
            }
            start.countDown();
            for (var future : futures) codes.add(future.get(60, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(codes).hasSize(1);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [order] WHERE idempotency_key IS NOT NULL", Integer.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, productId))
                .isEqualTo(quantity - 1);
    }

    @Autowired
    private com.n3.mebe.user.service.IUserService userService;
    @Autowired
    private tools.jackson.databind.ObjectMapper objectMapper;

    /** API người dùng không lộ mật khẩu; người chỉ có quyền sửa user không chiếm được tài khoản super admin. */
    @Test
    void userPasswords_areNeitherReturnedNorTakenOver() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        assertThat(tx.<String>execute(s -> {
            try {
                return objectMapper.writeValueAsString(userService.getAllUser());
            } catch (tools.jackson.core.JacksonException e) {
                throw new IllegalStateException(e);
            }
        })).contains("username").doesNotContain("password").doesNotContain("$2a$");

        int admin = jdbcTemplate.queryForObject("SELECT TOP 1 ur.user_id FROM iam_user_role ur "
                + "JOIN iam_role r ON r.role_id = ur.role_id WHERE r.code = 'SUPER_ADMIN'", Integer.class);
        Map<String, Object> before = jdbcTemplate.queryForMap("SELECT email, password FROM [user] WHERE user_id = ?", admin);
        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                new com.n3.mebe.shared.security.AuthenticatedUser(-1, "hr"), null,
                List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("user:update:all")));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            var request = new com.n3.mebe.user.dto.request.UserUpdateForAdminRequest();
            request.setEmail((String) before.get("email"));
            request.setPassword("chiem-tai-khoan");
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> userService.updateUserByIdForAdmin(admin, request))
                    .hasMessage(com.n3.mebe.shared.exception.ErrorCode.TARGET_HAS_MORE_ACCESS.getMessage());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertThat(jdbcTemplate.queryForMap("SELECT email, password FROM [user] WHERE user_id = ?", admin)).isEqualTo(before);
    }

    @Autowired
    private com.n3.mebe.branch.service.BranchService branchService;
    @Autowired
    private com.n3.mebe.inventory.service.WarehouseService warehouseService;
    @Autowired
    private com.n3.mebe.inventory.service.StockAdminService stockAdminService;
    @Autowired
    private com.n3.mebe.inventory.service.StockTransferService transferService;

    /** V7 và toàn bộ câu SQL của kho trên SQL Server thật: tạo cửa hàng, chuyển hàng khi web đang bán, đổi kho online. */
    @Test
    void multiStoreInventory_onSqlServer_keepsBooksBalanced() throws Exception {
        String unbalanced = "SELECT COUNT(*) FROM product p JOIN warehouse w ON w.is_online_source = 1 "
                + "LEFT JOIN stock_level l ON l.product_id = p.product_id AND l.warehouse_id = w.warehouse_id "
                + "WHERE p.quantity <> COALESCE(l.on_hand, 0)";
        String wrongLedger = "SELECT COUNT(*) FROM stock_level l WHERE l.on_hand <> COALESCE((SELECT SUM(m.quantity) "
                + "FROM stock_movement m WHERE m.warehouse_id = l.warehouse_id AND m.product_id = l.product_id), 0)";
        assertThat(jdbcTemplate.queryForObject(unbalanced, Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(wrongLedger, Integer.class)).isZero();

        var auth = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                new com.n3.mebe.shared.security.AuthenticatedUser(1, "admin"), null,
                org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("inventory:scope:all", "inventory:transfer"));
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
        int online = jdbcTemplate.queryForObject("SELECT warehouse_id FROM warehouse WHERE is_online_source = 1", Integer.class);
        try {
            var branch = branchService.create(new com.n3.mebe.branch.dto.BranchRequest("IT02", "Chi nhánh Quận 1", null, null, true, null));
            int store = warehouseService.list().stream().filter(w -> Integer.valueOf(branch.branchId()).equals(w.branchId()))
                    .findFirst().orElseThrow().warehouseId();
            int productId = jdbcTemplate.queryForObject("SELECT TOP 1 product_id FROM stock_level WHERE on_hand >= 10 ORDER BY product_id DESC", Integer.class);
            int before = jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, productId);

            int transferId = transferService.create(new com.n3.mebe.inventory.dto.TransferRequest(online, store, null,
                    List.of(new com.n3.mebe.inventory.dto.TransferRequest.Line(productId, 3)))).transferId();
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            ExecutorService pool = Executors.newFixedThreadPool(5);
            try {
                List<Future<?>> futures = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    futures.add(pool.submit(() -> tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(productId, 1), "IT"))));
                }
                futures.add(pool.submit(() -> {
                    org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
                    return transferService.ship(transferId);
                }));
                for (Future<?> f : futures) f.get(60, TimeUnit.SECONDS);
            } finally {
                pool.shutdownNow();
            }
            transferService.receive(transferId, new com.n3.mebe.inventory.dto.ReceiveTransferRequest(
                    List.of(new com.n3.mebe.inventory.dto.ReceiveTransferRequest.Line(productId, 3)), null));
            assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, productId)).isEqualTo(before - 7);

            stockAdminService.setMinStock(new com.n3.mebe.inventory.dto.MinStockRequest(store, productId, 5));
            assertThat(stockAdminService.search(store, "", com.n3.mebe.inventory.dto.StockFilter.LOW, 0, 10).items()).hasSize(1);
            assertThat(stockAdminService.search(store, "", com.n3.mebe.inventory.dto.StockFilter.OUT, 1, 5).items()).hasSize(5);
            assertThat(stockAdminService.movements(store, null, 0, 10).items()).hasSize(1);
            assertThat(transferService.search(com.n3.mebe.inventory.entity.StockTransferStatus.RECEIVED, 0, 10).items()).hasSize(1);

            warehouseService.setOnlineSource(store);
            assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, productId)).isEqualTo(3);
            assertThat(jdbcTemplate.queryForObject(unbalanced, Integer.class)).isZero();
        } finally {
            warehouseService.setOnlineSource(online);
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertThat(jdbcTemplate.queryForObject(unbalanced, Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(wrongLedger, Integer.class)).isZero();
    }

    @Autowired
    private IOrderPricingService pricingService;
    @Autowired
    private com.n3.mebe.notification.repository.IOutboxMailRepository outbox;

    /** Đặt hàng xong thì mail vào hộp thư đi (V8), và chỉ một instance giành được mail để gửi. */
    @Test
    void placedOrder_queuesMail_claimedOnce_onSqlServer() {
        PlaceOrderRequest request = new PlaceOrderRequest();
        OrderUserCreateRequest guest = new OrderUserCreateRequest();
        guest.setFirstName("Hộp");
        guest.setEmail("outbox@mail.com");
        request.setGuest(guest);
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(jdbcTemplate.queryForObject(
                "SELECT TOP 1 product_id FROM product WHERE quantity >= 2 AND price > 0 ORDER BY quantity DESC", Integer.class), 1)));
        String code = codCheckout.place(request, "it-outbox-key").getOrderCode();

        eventually(() -> assertThat(mailsTo("outbox@mail.com")).isEqualTo(1));
        Map<String, Object> mail = jdbcTemplate.queryForMap("SELECT mail_id, body, [status] FROM mail_outbox WHERE recipient = 'outbox@mail.com'");
        assertThat(mail.get("status")).isEqualTo("PENDING");
        assertThat((String) mail.get("body")).contains(code).contains("Hộp");
        long id = ((Number) mail.get("mail_id")).longValue();
        var pending = com.n3.mebe.notification.entity.OutboxStatus.PENDING;
        var now = java.time.LocalDateTime.now().plusSeconds(1);
        assertThat(outbox.findDue(pending, now, org.springframework.data.domain.Limit.of(50))).contains(id);
        assertThat(outbox.claim(id, pending, now, now.plusMinutes(5))).isEqualTo(1);
        assertThat(outbox.claim(id, pending, now, now.plusMinutes(5))).isZero();
    }

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    private com.n3.mebe.wishlist.service.impl.WishListService wishListJobs;
    @Autowired
    private net.javacrumbs.shedlock.core.LockProvider lockProvider;

    /** Khoá job (V9): instance khác đang giữ khoá thì job bị bỏ qua; nhả ra thì chạy được. */
    @Test
    void scheduledJob_isSkippedWhileAnotherInstanceHoldsTheLock() {
        jdbcTemplate.update("INSERT INTO wishlist (user_id, product_id, quantity, [status], estimated_date) "
                + "SELECT TOP 1 (SELECT TOP 1 user_id FROM [user]), product_id, 1000000, ?, '2020-01-01' FROM product",
                com.n3.mebe.wishlist.entity.WishListStatus.WAITING.getLabel());
        String overdue = "SELECT COUNT(*) FROM wishlist WHERE quantity = 1000000 AND estimated_date < '2021-01-01'";
        var other = lockProvider.lock(new net.javacrumbs.shedlock.core.LockConfiguration(java.time.Instant.now(),
                "wishlist-recheck", java.time.Duration.ofMinutes(5), java.time.Duration.ZERO)).orElseThrow();

        wishListJobs.updateWishListStatus();
        assertThat(jdbcTemplate.queryForObject(overdue, Integer.class)).isEqualTo(1);

        other.unlock();
        wishListJobs.updateWishListStatus();
        assertThat(jdbcTemplate.queryForObject(overdue, Integer.class)).isZero();
    }

    @Autowired
    private com.n3.mebe.auth.service.RefreshTokenService refreshTokens;

    /** Phiên đăng nhập (V10): khoá tài khoản là mọi thiết bị bị đăng xuất; xoá user thì phiên mất theo. */
    @Test
    void banningUser_revokesSessions_onSqlServer() {
        jdbcTemplate.update("INSERT INTO [user] (username, email, [status], role, point) VALUES ('phien', 'phien@mail.com', 'active', 'member', 0)");
        int id = jdbcTemplate.queryForObject("SELECT user_id FROM [user] WHERE username = 'phien'", Integer.class);
        String token = refreshTokens.rotate(refreshTokens.issue(id).raw()).raw();

        userService.setStatusUserForAdmin(id, com.n3.mebe.user.api.UserStatus.BANNED);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> refreshTokens.rotate(token))
                .hasMessage(com.n3.mebe.shared.exception.ErrorCode.SESSION_EXPIRED.getMessage());
        jdbcTemplate.update("DELETE FROM [user] WHERE user_id = ?", id);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ?", Integer.class, id)).isZero();
    }

    /** V12: dữ liệu vô nghĩa bị chặn ngay ở DB, kể cả khi code quên kiểm tra. */
    @Test
    void databaseRejectsBadRows() {
        int product = jdbcTemplate.queryForObject("SELECT MIN(product_id) FROM product", Integer.class);
        int order = jdbcTemplate.queryForObject("SELECT MIN(order_id) FROM [order]", Integer.class);
        jdbcTemplate.update("INSERT INTO [user] (username, phone, email) VALUES ('trung', '0911111111', 'trung1@mail.com')");
        String line = "INSERT INTO order_detail (order_id, product_id, product_name, quantity, price) VALUES ";

        org.assertj.core.api.SoftAssertions.assertSoftly(softly -> List.of(
                "INSERT INTO [user] (username, email) VALUES ('trung', 'trung2@mail.com')",
                "INSERT INTO [user] (phone, email) VALUES ('0911111111', 'trung3@mail.com')",
                "INSERT INTO voucher (voucher_code, discount_type, discount_value, quantity) VALUES ('SUMMER10', 'Percentage', 1, 1)",
                "INSERT INTO category ([name], slug) SELECT N'Trùng', slug FROM category WHERE category_id = 1",
                "INSERT INTO subcategory (parent_id, [name], slug) SELECT 1, N'Trùng', slug FROM subcategory WHERE subcategory_id = 1",
                line + "(NULL, " + product + ", N'x', 1, 1)",
                line + "(" + order + ", " + product + ", N'x', 0, 1)",
                line + "(" + order + ", " + product + ", N'x', 1, -1)",
                "UPDATE product SET quantity = -1 WHERE product_id = " + product,
                "UPDATE [order] SET [status] = N'Bay lên trời' WHERE order_id = " + order,
                "UPDATE [order] SET order_code = NULL WHERE order_id = " + order,
                "UPDATE payment SET payment_status = NULL WHERE order_id = " + order,
                "UPDATE review SET rate = 999"
        ).forEach(sql -> softly.assertThatThrownBy(() -> jdbcTemplate.update(sql)).as(sql)
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)));

        // Để trống thì không tính là trùng: tài khoản Google chưa có số điện thoại
        assertThat(jdbcTemplate.update("INSERT INTO [user] (phone, email) VALUES ('', 'trong1@mail.com'), ('', 'trong2@mail.com'), "
                + "(NULL, 'trong3@mail.com'), (NULL, 'trong4@mail.com')")).isEqualTo(4);
    }

    /** Thêm trạng thái mới trong enum mà quên migration thì test này đỏ, thay vì khách gặp lỗi 500. */
    @Test
    void statusChecks_acceptEveryEnumLabel() {
        Map<String, com.n3.mebe.shared.enums.LabeledEnum[]> checks = Map.of(
                "CK_order_status", com.n3.mebe.order.entity.OrderStatus.values(),
                "CK_order_payment_status", com.n3.mebe.payment.api.PaymentStatus.values(),
                "CK_order_type", com.n3.mebe.payment.api.PaymentMethod.values(),
                "CK_payment_status", com.n3.mebe.payment.api.PaymentStatus.values(),
                "CK_payment_type", com.n3.mebe.payment.api.PaymentMethod.values(),
                "CK_product_status", com.n3.mebe.catalog.api.ProductStatus.values(),
                "CK_wishlist_status", com.n3.mebe.wishlist.entity.WishListStatus.values());
        checks.forEach((name, labels) -> {
            List<String> definitions = jdbcTemplate.queryForList("SELECT definition FROM sys.check_constraints WHERE name = ?", String.class, name);
            assertThat(definitions).as(name).hasSize(1);
            for (var label : labels) assertThat(definitions.get(0)).as(name).contains("'" + label.getLabel() + "'");
        });
    }

    @Test
    void orderOver100Million_canBeSaved() {
        int order = jdbcTemplate.queryForObject("SELECT order_id FROM [order] WHERE order_code = 'ORD001'", Integer.class);
        BigDecimal before = jdbcTemplate.queryForObject("SELECT total_amount FROM [order] WHERE order_id = ?", BigDecimal.class, order);
        try {
            jdbcTemplate.update("UPDATE [order] SET total_amount = 250000000 WHERE order_id = ?", order);
            assertThat(jdbcTemplate.queryForObject("SELECT total_amount FROM [order] WHERE order_id = ?", BigDecimal.class, order))
                    .isEqualByComparingTo("250000000");
        } finally {
            jdbcTemplate.update("UPDATE [order] SET total_amount = ? WHERE order_id = ?", before, order);
        }
    }

    @Autowired
    private com.n3.mebe.catalog.service.IProductService productService;

    /** Có sổ kho thì không xoá hẳn được, và sổ còn nguyên; chưa từng nhập hàng thì xoá được. */
    @Test
    void deletingProduct_neverErasesStockHistory() {
        int warehouse = jdbcTemplate.queryForObject("SELECT warehouse_id FROM warehouse WHERE is_online_source = 1", Integer.class);
        int used = newProduct("Đã nhập kho");
        jdbcTemplate.update("INSERT INTO stock_movement (warehouse_id, product_id, type, quantity, balance_after) VALUES (?, ?, 'IN', 5, 5), (?, ?, 'OUT', -5, 0)",
                warehouse, used, warehouse, used);
        int unused = newProduct("Tạo nhầm");
        jdbcTemplate.update("INSERT INTO stock_level (warehouse_id, product_id) VALUES (?, ?)", warehouse, unused);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> productService.deleteProductReal(used))
                .hasMessageContaining("Không còn bán");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE product_id = ?", Integer.class, used)).isEqualTo(2);
        productService.deleteProductReal(unused);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM product WHERE product_id = ?", Integer.class, unused)).isZero();

        jdbcTemplate.update("DELETE FROM stock_movement WHERE product_id = ?", used);
        jdbcTemplate.update("DELETE FROM product WHERE product_id = ?", used);
    }

    private int newProduct(String name) {
        return jdbcTemplate.queryForObject("INSERT INTO product (subcategory_id, [name], price, quantity, total_sold, product_view, [status]) "
                + "OUTPUT INSERTED.product_id VALUES (1, ?, 1000, 0, 0, 0, N'Hết hàng')", Integer.class, name);
    }

    /** Một khách đặt 6 đơn khác hàng cùng lúc với một mã: chỉ một đơn được giảm. */
    @Test
    void memberUsesVoucherOnce_evenInParallel() throws Exception {
        jdbcTemplate.update("INSERT INTO [user] (username, email, [status], role, point) VALUES ('ham-ma', 'hamma@mail.com', 'active', 'member', 0)");
        int user = jdbcTemplate.queryForObject("SELECT user_id FROM [user] WHERE username = 'ham-ma'", Integer.class);
        jdbcTemplate.update("INSERT INTO voucher (voucher_code, discount_type, discount_value, quantity, is_active, is_public, date_start, date_end) "
                + "VALUES ('MOTLAN', 'Fixed Amount', 1000, 100, 1, 1, '2020-01-01', '2099-01-01')");
        int voucher = jdbcTemplate.queryForObject("SELECT voucher_id FROM voucher WHERE voucher_code = 'MOTLAN'", Integer.class);
        List<Integer> products = jdbcTemplate.queryForList(
                "SELECT TOP 6 product_id FROM product WHERE quantity >= 5 AND price > 1000 ORDER BY quantity DESC, product_id", Integer.class);

        List<Throwable> errors = inParallel(6, i -> {
            PlaceOrderRequest request = new PlaceOrderRequest();
            request.setUserId(user);
            request.setVoucherId(voucher);
            request.setShipAddress("1 Lê Lợi");
            request.setItem(List.of(new OrderItemRequest(products.get(i), 1)));
            orderService.placeOrder(request, com.n3.mebe.payment.api.PaymentMethod.COD, null);
        });

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [order] WHERE voucher_id = ?", Integer.class, voucher)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM voucher WHERE voucher_id = ?", Integer.class, voucher)).isEqualTo(99);
        // Các câu đọc đơn theo id khách trên SQL Server thật
        assertThat(orderQueries.getOrdersOfUser(user)).singleElement().satisfies(o -> {
            assertThat(o.getUserId()).isEqualTo(user);
            assertThat(o.getVoucherId()).isEqualTo(voucher);
        });
        assertThat(orderQueries.getOrdersListEmail("hamma@mail.com")).hasSize(1);
        assertThat(orderQueries.getTracking(user).order()).singleElement()
                .satisfies(o -> assertThat(o.items()).singleElement().satisfies(i -> assertThat(i.product().name()).isNotBlank()));
        assertThat(errors).hasSize(5).allSatisfy(e -> assertThat(e)
                .hasMessage(com.n3.mebe.shared.exception.ErrorCode.VOUCHER_USED.getMessage()));
    }

    @Autowired
    private com.n3.mebe.order.service.IOrderQueryService orderQueries;

    @Autowired
    private com.n3.mebe.user.service.impl.UserAccountService userAccounts;

    /** Sáu người đăng ký cùng một username cùng lúc: một người được, và người đó đăng nhập được. */
    @Test
    void sameUsernameInParallel_createsOneAccount() throws Exception {
        List<Throwable> errors = inParallel(6, i -> {
            var request = new com.n3.mebe.user.api.UserCreateRequest();
            request.setFirstName("A");
            request.setLastName("B");
            request.setUsername("cung-ten");
            request.setEmail("cungten" + i + "@mail.com");
            request.setPhoneNumber("092222222" + i);
            request.setPassword("matkhau1");
            userAccounts.register(request);
        });

        assertThat(errors).hasSize(5);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM [user] WHERE username = 'cung-ten'", Integer.class)).isEqualTo(1);
        assertThat(userService.findByUsername("cung-ten")).isPresent();
    }

    /** Lỗi trùng do database chặn ra tới người dùng là câu dễ hiểu, không phải lỗi 500. */
    @Test
    void duplicateCaughtByDatabase_isReadableOverHttp() throws Exception {
        String slug = jdbcTemplate.queryForObject("SELECT slug FROM category WHERE category_id = 1", String.class);
        var admin = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                new com.n3.mebe.shared.security.AuthenticatedUser(1, "admin"), null,
                org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("category:manage"));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/categories")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication(admin))
                        .contentType("application/json").content("{\"name\":\"Tên mới\",\"slug\":\"" + slug + "\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("Đường dẫn danh mục đã tồn tại")));
    }

    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    private com.n3.mebe.order.service.OrderMailer orderMailer;

    /** Tạo mail xác nhận bị lỗi lần đầu: đơn vẫn còn, và mail phải tới được khách ở lần chạy lại, đúng một mail. */
    @Test
    void orderMailFailsOnce_isRetriedUntilQueued() {
        Mockito.doThrow(new IllegalStateException("lỗi tạm thời")).doCallRealMethod().when(orderMailer).queueConfirmation(Mockito.any());

        codCheckout.place(guestOrder("thulai@mail.com"), "it-retry-key");

        eventually(() -> assertThat(mailsTo("thulai@mail.com")).isEqualTo(1));
        eventually(() -> assertThat(unfinishedEvents()).isZero());
        assertThat(mailsTo("thulai@mail.com")).isEqualTo(1);
    }

    /** Báo "đã có hàng" lỗi lần đầu thì khách đang chờ vẫn nhận được mail, không phải đợi tới nửa đêm. */
    @Test
    void backInStockFailsOnce_isRetried() {
        int warehouse = jdbcTemplate.queryForObject("SELECT warehouse_id FROM warehouse WHERE is_online_source = 1", Integer.class);
        int product = newProduct("Hàng khách đang chờ");
        jdbcTemplate.update("INSERT INTO [user] (username, email, first_name, last_name, [status], role, point) "
                + "VALUES ('cho-hang', 'chohang@mail.com', 'A', 'B', 'active', 'member', 0)");
        jdbcTemplate.update("INSERT INTO wishlist (user_id, product_id, quantity, [status], estimated_date) "
                + "SELECT user_id, ?, 1, N'Chờ thông báo', '2099-01-01' FROM [user] WHERE username = 'cho-hang'", product);
        Mockito.doThrow(new IllegalStateException("lỗi tạm thời")).doCallRealMethod().when(wishListJobs).notifyBackInStock(product);

        new TransactionTemplate(transactionManager).executeWithoutResult(s -> stockLedger.post(warehouse, Map.of(product, 5),
                com.n3.mebe.inventory.entity.StockMovementType.OPENING, null, null));

        eventually(() -> assertThat(mailsTo("chohang@mail.com")).isEqualTo(1));
    }

    @Autowired
    private com.n3.mebe.inventory.service.StockLedger stockLedger;

    private PlaceOrderRequest guestOrder(String email) {
        PlaceOrderRequest request = new PlaceOrderRequest();
        OrderUserCreateRequest guest = new OrderUserCreateRequest();
        guest.setFirstName("Khách");
        guest.setEmail(email);
        request.setGuest(guest);
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(jdbcTemplate.queryForObject(
                "SELECT TOP 1 product_id FROM product WHERE quantity >= 2 AND price > 0 ORDER BY quantity DESC", Integer.class), 1)));
        return request;
    }

    private int mailsTo(String email) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM mail_outbox WHERE recipient = ?", Integer.class, email);
    }

    /** App tắt khi đang xử lý: event nằm lại ở PROCESSING, không ai đụng tới. Phải được nhặt lên và chạy tiếp. */
    @Test
    void eventLeftByDeadInstance_isPickedUp() {
        codCheckout.place(guestOrder("dodang@mail.com"), "it-crash-key");
        eventually(() -> assertThat(mailsTo("dodang@mail.com")).isEqualTo(1));
        eventually(() -> assertThat(unfinishedEvents()).isZero());
        jdbcTemplate.update("DELETE FROM mail_outbox WHERE recipient = 'dodang@mail.com'");
        int orderId = jdbcTemplate.queryForObject("SELECT order_id FROM [order] WHERE email = 'dodang@mail.com'", Integer.class);
        assertThat(jdbcTemplate.update("UPDATE EVENT_PUBLICATION SET STATUS = 'PROCESSING', COMPLETION_DATE = NULL, "
                + "PUBLICATION_DATE = DATEADD(MINUTE, -10, PUBLICATION_DATE), "
                + "LAST_RESUBMISSION_DATE = DATEADD(MINUTE, -10, LAST_RESUBMISSION_DATE) "
                + "WHERE SERIALIZED_EVENT = ?", "{\"orderId\":" + orderId + "}")).isEqualTo(1);

        eventually(() -> assertThat(mailsTo("dodang@mail.com")).isEqualTo(1));
        eventually(() -> assertThat(unfinishedEvents()).isZero());
    }

    /** Đơn không lưu được thì event cũng không được ở lại, nếu không khách nhận mail cho đơn không có. */
    @Test
    void rolledBackOrder_leavesNoEvent() {
        int before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM EVENT_PUBLICATION", Integer.class);

        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            codCheckout.place(guestOrder("rollback@mail.com"), "it-rollback-event");
            s.setRollbackOnly();
        });

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM EVENT_PUBLICATION", Integer.class)).isEqualTo(before);
        assertThat(mailsTo("rollback@mail.com")).isZero();
    }

    private int unfinishedEvents() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM EVENT_PUBLICATION WHERE STATUS <> 'COMPLETED'", Integer.class);
    }

    private static void eventually(org.awaitility.core.ThrowingRunnable check) {
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(20)).untilAsserted(check);
    }

    private interface Task {
        void run(int index) throws Exception;
    }

    /** Chạy cùng lúc, trả về lỗi của những lượt thất bại. */
    private static List<Throwable> inParallel(int threads, Task task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Throwable> errors = new ArrayList<>();
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    task.run(index);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                try {
                    f.get(60, TimeUnit.SECONDS);
                } catch (java.util.concurrent.ExecutionException e) {
                    errors.add(e.getCause());
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return errors;
    }
}
