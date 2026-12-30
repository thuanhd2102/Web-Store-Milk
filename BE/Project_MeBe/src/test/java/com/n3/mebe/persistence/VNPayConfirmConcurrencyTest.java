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
import com.n3.mebe.order.service.impl.VNPayCheckoutService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService.Status;
import com.n3.mebe.payment.dto.PendingPayment;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.payment.service.impl.PaymentService;
import com.n3.mebe.payment.service.impl.VNPayService;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** URL quay về và nhiều lần IPN tới CÙNG LÚC cho một lần thanh toán: chỉ một đơn, trừ kho một lần. DB thật (H2). */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_vnpay;MODE=MSSQLServer;DATABASE_TO_UPPER=false;LOCK_TIMEOUT=20000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.hikari.maximum-pool-size=20",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@org.springframework.context.annotation.Import(InventoryTestSupport.Config.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class VNPayConfirmConcurrencyTest {

    @Autowired private IProductRepository productRepository;
    @Autowired private IOrderRepository orderRepository;
    @Autowired private IOrderDetailsRepository orderDetailsRepository;
    @Autowired private IPaymentRepository paymentRepository;
    @Autowired private com.n3.mebe.inventory.service.IStockService stockService;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private VNPayService vnPayService;
    private VNPayCheckoutService checkout;

    @BeforeEach
    void setUp() {
        jdbc.execute("CREATE UNIQUE NULLS DISTINCT INDEX IF NOT EXISTS UX_payment_gateway_txn_ref ON payment (gateway_txn_ref)");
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
        when(transactional.placeOrder(any(), any(), any())).thenAnswer(i ->
                tx.execute(s -> real.placeOrder(i.getArgument(0), i.getArgument(1), i.getArgument(2))));
        vnPayService = mock(VNPayService.class);
        checkout = new VNPayCheckoutService(vnPayService, transactional, paymentRepository);
    }

    @Test
    void sameCallbackInParallel_plentyInStock_oneOrder() throws Exception {
        assertOneOrder(10, 8);
    }

    @Test
    void sameCallbackInParallel_lastItem_isNotReportedAsOutOfStock() throws Exception {
        assertOneOrder(2, 0);
    }

    private void assertOneOrder(int stock, int stockAfter) throws Exception {
        Product product = new Product();
        product.setName("Sữa");
        product.setPrice(new BigDecimal("100000"));
        product.setSalePrice(BigDecimal.ZERO);
        product.setQuantity(stock);
        product.setStatus(ProductStatus.IN_STOCK);
        int productId = productRepository.save(product).getProductId();
        InventoryTestSupport.syncLevels(jdbc);

        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setGuest(new OrderUserCreateRequest());
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(productId, 2)));
        BigDecimal amount = new BigDecimal("200000");
        when(vnPayService.verify(any())).thenReturn(Optional.of(new VNPayCallback("REF1", "TXN1", amount, true, "00")));
        when(vnPayService.findPending("REF1")).thenReturn(Optional.of(new PendingPayment(request, amount, null)));

        int calls = 10;
        ExecutorService pool = Executors.newFixedThreadPool(calls);
        CountDownLatch start = new CountDownLatch(1);
        List<Status> statuses = new ArrayList<>();
        try {
            List<Future<Status>> futures = new ArrayList<>();
            for (int i = 0; i < calls; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return checkout.confirm(Map.of()).status();
                }));
            }
            start.countDown();
            for (Future<Status> f : futures) statuses.add(f.get(60, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertThat(statuses).containsOnly(Status.CONFIRMED, Status.ALREADY_CONFIRMED);
        assertThat(statuses.stream().filter(s -> s == Status.CONFIRMED)).hasSize(1);
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(paymentRepository.count()).isEqualTo(1);
        assertThat(productRepository.findById(productId).orElseThrow().getQuantity()).isEqualTo(stockAfter);
    }
}
