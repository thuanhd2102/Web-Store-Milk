package com.n3.mebe.persistence;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.branch.dto.BranchRequest;
import com.n3.mebe.branch.service.BranchService;
import com.n3.mebe.inventory.dto.MinStockRequest;
import com.n3.mebe.inventory.dto.ReceiveTransferRequest;
import com.n3.mebe.inventory.dto.StockAdjustmentRequest;
import com.n3.mebe.inventory.dto.StockAdjustmentRequest.Type;
import com.n3.mebe.inventory.dto.StockFilter;
import com.n3.mebe.inventory.dto.TransferRequest;
import com.n3.mebe.inventory.dto.WarehouseRequest;
import com.n3.mebe.inventory.dto.WarehouseResponse;
import com.n3.mebe.inventory.entity.StockTransferStatus;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.inventory.service.StockAdminService;
import com.n3.mebe.inventory.service.StockTransferService;
import com.n3.mebe.inventory.service.WarehouseService;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.AuthenticatedUser;
import com.n3.mebe.shared.exception.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Trừ kho trên DB thật (H2 chế độ SQL Server), mỗi thao tác trong transaction riêng như request thật.
 * Không cần Docker.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_stock;MODE=MSSQLServer;DATABASE_TO_UPPER=false;LOCK_TIMEOUT=20000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.hikari.maximum-pool-size=20",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(InventoryTestSupport.Config.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED) // mỗi bước tự mở transaction, không bọc cả test
class StockConcurrencyTest {

    @Autowired
    private IProductRepository productRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    @Autowired
    private IStockService stockService;
    @Autowired
    private StockAdminService stockAdmin;
    @Autowired
    private StockTransferService transfers;
    @Autowired
    private WarehouseService warehouses;
    @Autowired
    private BranchService branches;
    @Autowired
    private JdbcTemplate jdbc;

    private int online;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        InventoryTestSupport.reset(jdbc);
        productRepository.deleteAll();
        online = InventoryTestSupport.onlineWarehouse(jdbc);
    }

    @Test
    void fiftyConcurrentBuyers_tenInStock_exactlyTenSucceed() throws Exception {
        int productId = saveProduct(10).getProductId();
        int buyers = 50;
        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < buyers; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(productId, 1), "DH1"));
                        return true;
                    } catch (AppException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            int succeeded = 0;
            for (Future<Boolean> r : results) {
                if (r.get(60, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }

            Product product = productRepository.findById(productId).orElseThrow();
            assertThat(succeeded).isEqualTo(10);
            assertThat(product.getQuantity()).isZero();
            assertThat(product.getTotalSold()).isEqualTo(10);
            assertThat(product.getStatus()).isEqualTo(ProductStatus.OUT_OF_STOCK);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void secondItemOutOfStock_rollsBackFirstItem() {
        int p1 = saveProduct(5).getProductId();
        int p2 = saveProduct(1).getProductId();
        Map<Integer, Integer> items = new LinkedHashMap<>();
        items.put(p1, 2);
        items.put(p2, 3);

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> stockService.sellOnline(items, "DH1")))
                .isInstanceOf(AppException.class);

        assertThat(productRepository.findById(p1).orElseThrow().getQuantity()).isEqualTo(5);
        assertThat(productRepository.findById(p2).orElseThrow().getQuantity()).isEqualTo(1);
    }

    @Test
    void releaseStock_restocksAndMarksInStock() {
        int productId = saveProduct(1).getProductId();
        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(productId, 1), "DH1"));

        tx.executeWithoutResult(s -> stockService.returnSale(online, Map.of(productId, 1), "DH1"));

        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.getQuantity()).isEqualTo(1);
        assertThat(product.getTotalSold()).isZero();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.IN_STOCK);
    }

    /** Huỷ đơn của sản phẩm đã ngừng bán: hàng về kho nhưng web không tự bán lại. */
    @Test
    void returnSale_keepsDiscontinuedProductOffTheShelf() {
        int productId = saveProduct(1).getProductId();
        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(productId, 1), "DH1"));
        jdbc.update("UPDATE product SET [status] = ? WHERE product_id = ?", ProductStatus.DISCONTINUED.getLabel(), productId);

        tx.executeWithoutResult(s -> stockService.returnSale(online, Map.of(productId, 1), "DH1"));

        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.getQuantity()).isEqualTo(1);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.DISCONTINUED);
    }

    @Test
    void staleProductEdit_afterStockChanged_isRejectedByVersion() {
        Product stale = saveProduct(10); // admin mở form sửa sản phẩm với bản này
        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(stale.getProductId(), 3), "DH1"));

        stale.setQuantity(100); // admin lưu, vẫn giữ version cũ

        assertThatThrownBy(() -> productRepository.save(stale))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(productRepository.findById(stale.getProductId()).orElseThrow().getQuantity()).isEqualTo(7);
    }

    // ---------- Kho, nhiều cửa hàng ----------

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    /** Bất biến: tổng sổ kho cộng tồn đầu bằng tồn, và số trên web bằng tồn kho online. */
    private void assertBooksBalance(int productId, int opening) {
        jdbc.queryForList("SELECT warehouse_id, on_hand FROM stock_level WHERE product_id = ?", productId).forEach(row -> {
            int warehouse = ((Number) row.get("warehouse_id")).intValue();
            int posted = jdbc.queryForObject("SELECT COALESCE(SUM(quantity), 0) FROM stock_movement "
                    + "WHERE product_id = ? AND warehouse_id = ?", Integer.class, productId, warehouse);
            assertThat(posted + (warehouse == online ? opening : 0)).isEqualTo(((Number) row.get("on_hand")).intValue());
        });
        int source = jdbc.queryForObject("SELECT warehouse_id FROM warehouse WHERE is_online_source = TRUE", Integer.class);
        assertThat(quantity(productId)).isEqualTo(onHand(source, productId));
    }

    @Test
    void newBranch_getsItsOwnWarehouse_andStaffSeeOnlyTheirs() {
        login(1, "inventory:scope:all");
        int branchId = branch("CH02").branchId();
        WarehouseResponse own = warehouses.list().stream().filter(w -> "KHO-CH02".equals(w.code())).findFirst().orElseThrow();
        assertThat(own.branchId()).isEqualTo(branchId);

        jdbc.update("INSERT INTO staff_branch (user_id, branch_id) VALUES (50, ?)", branchId);
        login(50, "inventory:read", "inventory:adjust");
        assertThat(warehouses.list()).filteredOn(WarehouseResponse::accessible).extracting(WarehouseResponse::code)
                .containsExactly("KHO-CH02");
        assertThat(stockAdmin.search(own.warehouseId(), "", StockFilter.ALL, 0, 10).items()).isEmpty();
        assertError(() -> stockAdmin.search(online, "", StockFilter.ALL, 0, 10), ErrorCode.WAREHOUSE_FORBIDDEN);
        int productId = saveProduct(5).getProductId();
        assertError(() -> adjust(online, Type.RECEIPT, productId, 1, null), ErrorCode.WAREHOUSE_FORBIDDEN);
    }

    @Test
    void receiptAndDisposal_onOnlineWarehouse_moveWebQuantityToo() {
        login(1, "inventory:scope:all");
        int productId = saveProduct(0).getProductId();
        jdbc.update("UPDATE product SET status = N'Hết hàng' WHERE product_id = ?", productId);

        adjust(online, Type.RECEIPT, productId, 10, null);
        assertThat(productRepository.findById(productId).orElseThrow().getStatus()).isEqualTo(ProductStatus.IN_STOCK);
        adjust(online, Type.DISPOSAL, productId, 4, null);
        assertThat(quantity(productId)).isEqualTo(6);
        assertError(() -> adjust(online, Type.DISPOSAL, productId, 7, null), ErrorCode.STOCK_NOT_ENOUGH);
        assertError(() -> adjust(online, Type.RECEIPT, productId, 0, null), ErrorCode.STOCK_QUANTITY_INVALID);
        assertBooksBalance(productId, 0);
    }

    /** Sổ có 50, trong lúc đếm bán 2, đếm được 48: không chênh lệch thêm. */
    @Test
    void count_ignoresSalesDuringCounting() {
        login(1, "inventory:scope:all");
        int productId = saveProduct(50).getProductId();
        tx.executeWithoutResult(s -> stockService.sellOnline(Map.of(productId, 2), "DH1"));

        adjust(online, Type.COUNT, productId, 50, 50);
        assertThat(quantity(productId)).isEqualTo(48);
        adjust(online, Type.COUNT, productId, 45, 48);
        assertThat(quantity(productId)).isEqualTo(45);
        assertBooksBalance(productId, 50);
    }

    @Test
    void transfer_shipsThenReceives_andShortageNeedsNote() {
        login(1, "inventory:scope:all", "inventory:transfer");
        int productId = saveProduct(10).getProductId();
        int second = warehouse("KHO2");
        int id = transfer(online, second, productId, 6);
        assertThat(onHand(online, productId)).isEqualTo(10);

        transfers.ship(id);
        assertThat(onHand(online, productId)).isEqualTo(4);
        assertThat(quantity(productId)).isEqualTo(4);
        assertError(() -> transfers.ship(id), ErrorCode.TRANSFER_WRONG_STATUS);
        assertError(() -> receive(id, productId, 7, null), ErrorCode.TRANSFER_RECEIVED_INVALID);
        assertError(() -> receive(id, productId, 5, " "), ErrorCode.TRANSFER_MISSING_NOTE);

        assertThat(receive(id, productId, 5, "Móp 1 hộp").status()).isEqualTo(StockTransferStatus.RECEIVED);
        assertThat(onHand(second, productId)).isEqualTo(5);
        assertThat(quantity(productId)).isEqualTo(4);
        assertThat(transfers.search(null, 0, 10).items()).hasSize(1);
        assertBooksBalance(productId, 10);
    }

    @Test
    void transfer_cancelledAfterShipping_returnsGoods_andTooManyIsRejected() {
        login(1, "inventory:scope:all", "inventory:transfer");
        int productId = saveProduct(3).getProductId();
        int second = warehouse("KHO2");
        int id = transfer(online, second, productId, 3);
        transfers.ship(id);
        assertThat(productRepository.findById(productId).orElseThrow().getStatus()).isEqualTo(ProductStatus.OUT_OF_STOCK);
        transfers.cancel(id);
        assertThat(quantity(productId)).isEqualTo(3);

        int tooMany = transfer(online, second, productId, 4);
        assertError(() -> transfers.ship(tooMany), ErrorCode.STOCK_NOT_ENOUGH);
        assertThat(jdbc.queryForObject("SELECT status FROM stock_transfer WHERE transfer_id = ?", String.class, tooMany)).isEqualTo("DRAFT");
        assertBooksBalance(productId, 3);
    }

    @Test
    void shipClickedTwiceAtOnce_takesStockOnce() throws Exception {
        login(1, "inventory:scope:all", "inventory:transfer");
        int productId = saveProduct(10).getProductId();
        int id = transfer(online, warehouse("KHO2"), productId, 3);
        assertThat(together(8, () -> transfers.ship(id))).isEqualTo(1);
        assertThat(quantity(productId)).isEqualTo(7);
        assertBooksBalance(productId, 10);
    }

    /** Web bán trong lúc nhân viên xuất huỷ: không bao giờ bán quá, hai con số luôn khớp. */
    @Test
    void salesAndDisposalsInParallel_neverOversell() throws Exception {
        login(1, "inventory:scope:all");
        int productId = saveProduct(20).getProductId();
        java.util.concurrent.atomic.AtomicInteger turn = new java.util.concurrent.atomic.AtomicInteger();
        int done = together(40, () -> turn.incrementAndGet() % 2 == 0
                ? adjust(online, Type.DISPOSAL, productId, 1, null)
                : tx.execute(s -> stockService.sellOnline(Map.of(productId, 1), "DH1")));
        assertThat(done).isEqualTo(20);
        assertThat(quantity(productId)).isZero();
        assertBooksBalance(productId, 20);
    }

    @Test
    void switchingOnlineWarehouse_changesWebQuantity_andOldOrdersReturnToOldWarehouse() {
        login(1, "inventory:scope:all", "inventory:transfer");
        int productId = saveProduct(10).getProductId();
        int second = warehouse("KHO2");
        adjust(second, Type.RECEIPT, productId, 3, null);
        assertThat(quantity(productId)).isEqualTo(10);
        int soldFrom = tx.execute(s -> stockService.sellOnline(Map.of(productId, 4), "DH1"));

        warehouses.setOnlineSource(second);
        assertThat(quantity(productId)).isEqualTo(3);
        tx.executeWithoutResult(s -> stockService.returnSale(soldFrom, Map.of(productId, 4), "DH1"));

        assertThat(onHand(online, productId)).isEqualTo(10);
        assertThat(quantity(productId)).isEqualTo(3);
        assertThat(productRepository.findById(productId).orElseThrow().getTotalSold()).isZero();
        assertBooksBalance(productId, 10);
    }

    @Test
    void warehouse_cannotBeClosed_whileOnlineOrHoldingStock() {
        login(1, "inventory:scope:all");
        int productId = saveProduct(1).getProductId();
        int second = warehouse("KHO2");
        adjust(second, Type.RECEIPT, productId, 1, null);
        assertError(() -> warehouses.update(online, new WarehouseRequest("ONLINE", "Kho", null, null, false, 0L)), ErrorCode.WAREHOUSE_IS_ONLINE);
        assertError(() -> warehouses.update(second, new WarehouseRequest("KHO2", "Kho", null, null, false, 0L)), ErrorCode.WAREHOUSE_NOT_EMPTY);
        adjust(second, Type.DISPOSAL, productId, 1, null);
        assertThat(warehouses.update(second, new WarehouseRequest("KHO2", "Kho", null, null, false, 0L)).active()).isFalse();
        assertError(() -> adjust(second, Type.RECEIPT, productId, 1, null), ErrorCode.WAREHOUSE_INACTIVE);
        var branch = branch("CH02");
        assertError(() -> branches.update(branch.branchId(), new BranchRequest("CH02", "X", null, null, false, branch.version())),
                ErrorCode.BRANCH_HAS_WAREHOUSE);
    }

    @Test
    void minStock_listsLowProducts() {
        login(1, "inventory:scope:all");
        int productId = saveProduct(3).getProductId();
        saveProduct(100);
        int second = warehouse("KHO2");
        stockAdmin.setMinStock(new MinStockRequest(online, productId, 5));
        stockAdmin.setMinStock(new MinStockRequest(second, productId, 5)); // chưa từng có hàng ở kho này
        assertThat(stockAdmin.search(online, "", StockFilter.LOW, 0, 10).items()).extracting("productId").containsExactly(productId);
        assertThat(stockAdmin.search(second, "sữa", StockFilter.OUT, 0, 10).totalItems()).isEqualTo(2);
        assertThat(warehouses.list()).extracting(WarehouseResponse::lowStockCount).containsExactly(1L, 1L);
        adjust(online, Type.RECEIPT, productId, 3, null);
        assertThat(stockAdmin.movements(online, productId, 0, 10).items()).extracting("balanceAfter").containsExactly(6);
    }

    private static void login(int userId, String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedUser(userId, "user" + userId), null, AuthorityUtils.createAuthorityList(authorities)));
    }

    /** Chạy cùng lúc trên nhiều luồng với cùng người đăng nhập, trả về số lần thành công. */
    private static int together(int times, Callable<?> action) throws Exception {
        var context = SecurityContextHolder.getContext();
        ExecutorService pool = Executors.newFixedThreadPool(times);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                futures.add(pool.submit(() -> {
                    SecurityContextHolder.setContext(context);
                    start.await();
                    try {
                        action.call();
                        return true;
                    } catch (AppException | ObjectOptimisticLockingFailureException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            int succeeded = 0;
            for (Future<Boolean> f : futures) if (f.get(60, TimeUnit.SECONDS)) succeeded++;
            return succeeded;
        } finally {
            pool.shutdownNow();
        }
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(code);
    }

    private com.n3.mebe.branch.dto.BranchResponse branch(String code) {
        return branches.create(new BranchRequest(code, "Cửa hàng " + code, null, null, true, null));
    }

    private int warehouse(String code) {
        return warehouses.create(new WarehouseRequest(code, "Kho " + code, null, null, true, null)).warehouseId();
    }

    private Object adjust(int warehouseId, Type type, int productId, int quantity, Integer expected) {
        return stockAdmin.adjust(new StockAdjustmentRequest(warehouseId, type, "Lý do",
                List.of(new StockAdjustmentRequest.Line(productId, quantity, expected))));
    }

    private int transfer(int from, int to, int productId, int quantity) {
        return transfers.create(new TransferRequest(from, to, null, List.of(new TransferRequest.Line(productId, quantity)))).transferId();
    }

    private com.n3.mebe.inventory.dto.TransferResponse receive(int id, int productId, int quantity, String note) {
        return transfers.receive(id, new ReceiveTransferRequest(List.of(new ReceiveTransferRequest.Line(productId, quantity)), note));
    }

    private int quantity(int productId) {
        return productRepository.findById(productId).orElseThrow().getQuantity();
    }

    private int onHand(int warehouseId, int productId) {
        return jdbc.queryForObject("SELECT on_hand FROM stock_level WHERE warehouse_id = ? AND product_id = ?",
                Integer.class, warehouseId, productId);
    }

    private Product saveProduct(int quantity) {
        Product p = new Product();
        p.setName("Sữa " + System.nanoTime());
        p.setPrice(new BigDecimal("100000"));
        p.setQuantity(quantity);
        p.setStatus(ProductStatus.IN_STOCK);
        p = productRepository.save(p);
        jdbc.update("INSERT INTO stock_level (warehouse_id, product_id, on_hand, min_stock) VALUES (?, ?, ?, 0)",
                online, p.getProductId(), quantity);
        return p;
    }
}
