package com.n3.mebe.persistence;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.service.impl.ProductService;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.OrderUserCreateRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.order.service.impl.OrderPricingService;
import com.n3.mebe.order.service.impl.OrderService;
import com.n3.mebe.order.service.impl.CodCheckoutService;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.payment.service.impl.PaymentService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.idempotency.IdempotencyTokenFactory;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Bấm "Đặt hàng" nhiều lần CÙNG LÚC với một Idempotency-Key: chỉ một đơn, trừ kho một lần. DB thật (H2). */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_cod;MODE=MSSQLServer;DATABASE_TO_UPPER=false;LOCK_TIMEOUT=20000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.hikari.maximum-pool-size=20",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@org.springframework.context.annotation.Import(InventoryTestSupport.Config.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CodDoubleClickTest {

    @Autowired private IProductRepository productRepository;
    @Autowired private IOrderRepository orderRepository;
    @Autowired private IOrderDetailsRepository orderDetailsRepository;
    @Autowired private IPaymentRepository paymentRepository;
    @Autowired private com.n3.mebe.inventory.service.IStockService stockService;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private CodCheckoutService checkout;

    @BeforeEach
    void setUp() {
        jdbc.execute("CREATE UNIQUE NULLS DISTINCT INDEX IF NOT EXISTS UX_order_idempotency_key ON [order] (idempotency_key)");
        paymentRepository.deleteAll();
        orderDetailsRepository.deleteAll();
        orderRepository.deleteAll();
        InventoryTestSupport.reset(jdbc);
        productRepository.deleteAll();
        InventoryTestSupport.onlineWarehouse(jdbc);

        ProductService productService = new ProductService(productRepository, null, null, null, null, null, stockService);
        OrderService real = new OrderService(orderRepository, orderDetailsRepository, null, null, null, productService, stockService,
                new OrderPricingService(productService, null), null, event -> { },
                new PaymentService(paymentRepository), productRepository, paymentRepository, null, null);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        IOrderService transactional = mock(IOrderService.class);
        when(transactional.placeOrder(any(), any(), any(), any())).thenAnswer(i ->
                tx.execute(s -> real.placeOrder(i.getArgument(0), i.getArgument(1), i.getArgument(2), i.getArgument(3))));
        checkout = new CodCheckoutService(transactional, orderRepository, new IdempotencyTokenFactory(new ObjectMapper()));
    }

    @Test
    void doubleClick_oneOrder_everyoneGetsTheSameCode() throws Exception {
        PlaceOrderRequest request = request(saveProduct(10));

        assertThat(clickTogether(request, "checkout-key-1")).hasSize(1);
        assertThat(checkout.place(request, "checkout-key-1").getOrderCode()).isNotNull();
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(stock(request)).isEqualTo(8);
    }

    @Test
    void doubleClick_onLastItem_isNotReportedAsOutOfStock() throws Exception {
        PlaceOrderRequest request = request(saveProduct(2));

        assertThat(clickTogether(request, "checkout-key-2")).hasSize(1);
        assertThat(stock(request)).isZero();
    }

    @Test
    void newKey_orNoKey_isANewOrder() {
        PlaceOrderRequest request = request(saveProduct(10));
        checkout.place(request, "checkout-key-3");
        checkout.place(request, "checkout-key-4");
        checkout.place(request, null);
        checkout.place(request, null);

        assertThat(orderRepository.count()).isEqualTo(4);
    }

    @Test
    void sameKey_differentOrder_isRejected() {
        PlaceOrderRequest request = request(saveProduct(10));
        checkout.place(request, "checkout-key-5");
        request.getItem().get(0).setQuantity(3);

        assertThatThrownBy(() -> checkout.place(request, "checkout-key-5")).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        assertThat(orderRepository.count()).isEqualTo(1);
    }

    @Test
    void failedOrder_canBeRetriedWithSameKey() {
        int productId = saveProduct(1);
        PlaceOrderRequest request = request(productId);
        assertThatThrownBy(() -> checkout.place(request, "checkout-key-6")).isInstanceOf(AppException.class);
        jdbc.update("UPDATE product SET quantity = 5 WHERE product_id = ?", productId);
        InventoryTestSupport.syncLevels(jdbc);

        assertThat(checkout.place(request, "checkout-key-6")).isNotNull();
        assertThat(orderRepository.count()).isEqualTo(1);
    }

    private Set<String> clickTogether(PlaceOrderRequest request, String key) throws Exception {
        int clicks = 10;
        ExecutorService pool = Executors.newFixedThreadPool(clicks);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < clicks; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return checkout.place(request, key).getOrderCode();
                }));
            }
            start.countDown();
            Set<String> codes = new HashSet<>();
            for (Future<String> f : futures) codes.add(f.get(60, TimeUnit.SECONDS));
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    private int stock(PlaceOrderRequest request) {
        return productRepository.findById(request.getItem().get(0).getProductId()).orElseThrow().getQuantity();
    }

    private int saveProduct(int stock) {
        Product product = new Product();
        product.setName("Sữa");
        product.setPrice(new BigDecimal("100000"));
        product.setSalePrice(BigDecimal.ZERO);
        product.setQuantity(stock);
        product.setStatus(ProductStatus.IN_STOCK);
        int id = productRepository.save(product).getProductId();
        InventoryTestSupport.syncLevels(jdbc);
        return id;
    }

    private static PlaceOrderRequest request(int productId) {
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setGuest(new OrderUserCreateRequest());
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(productId, 2)));
        return request;
    }
}
