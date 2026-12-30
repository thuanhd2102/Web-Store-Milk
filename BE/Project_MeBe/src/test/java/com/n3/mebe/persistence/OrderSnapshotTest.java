package com.n3.mebe.persistence;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.mapper.ProductMapper;
import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.dto.response.OrderTrackingResponse.TrackedOrder;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.mapper.OrderDetailsMapper;
import com.n3.mebe.order.mapper.OrderMapper;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.impl.OrderPricingService;
import com.n3.mebe.order.service.impl.OrderQueryService;
import com.n3.mebe.order.service.impl.OrderService;
import com.n3.mebe.order.dto.request.OrderItemRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.service.impl.ProductService;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.payment.service.impl.PaymentService;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.mapper.AddressMapper;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.voucher.mapper.VoucherMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Đơn hàng là việc ĐÃ xảy ra: admin sửa sản phẩm về sau thì đơn cũ vẫn phải nói đúng những gì khách đã mua. */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_snapshot;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(InventoryTestSupport.Config.class)
class OrderSnapshotTest {

    @Autowired private TestEntityManager em;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private IProductRepository productRepository;
    @Autowired private IOrderRepository orderRepository;
    @Autowired private IOrderDetailsRepository orderDetailsRepository;
    @Autowired private IPaymentRepository paymentRepository;
    @Autowired private IStockService stockService;

    private OrderService orderService;
    private OrderQueryService queryService;
    private User buyer;

    @BeforeEach
    void setUp() {
        InventoryTestSupport.onlineWarehouse(jdbc);
        buyer = new User();
        buyer.setUsername("buyer");
        buyer.setEmail("buyer@mail.com");
        em.persist(buyer);
        IUserService userService = mock(IUserService.class);
        when(userService.getUserById(buyer.getUserId())).thenReturn(buyer);
        ProductService productService = new ProductService(productRepository, null, null, null, null);
        orderService = new OrderService(orderRepository, orderDetailsRepository, userService, stockService,
                new OrderPricingService(productService, null), null, event -> { },
                new PaymentService(paymentRepository), null);
        queryService = new OrderQueryService(orderRepository, orderDetailsRepository,
                new OrderMapper(new VoucherMapper(), new AddressMapper()), new OrderDetailsMapper(new ProductMapper()));
    }

    @Test
    void renamingAProduct_doesNotRewriteOldOrders() {
        Product product = saveProduct("Sữa A 400g", "a.png");
        Order order = buy(product, 2);

        Product managed = em.find(Product.class, product.getProductId());
        managed.setName("Sữa A 900g (mẫu mới)");
        managed.setImages("moi.png");
        managed.setPrice(new BigDecimal("999000"));
        em.flush();
        em.clear();

        OrderDetailsResponse line = queryService.getOrderDetailsById(order.getOrderId()).get(0);
        assertThat(line.getProduct().name()).isEqualTo("Sữa A 400g");
        assertThat(line.getProduct().images()).isEqualTo("a.png");
        assertThat(line.getPrice()).isEqualByComparingTo("100000");

        TrackedOrder tracked = queryService.getTracking(buyer.getUserId()).order().get(0);
        assertThat(tracked.items().get(0).product().name()).isEqualTo("Sữa A 400g");
        assertThat(tracked.items().get(0).product().images()).isEqualTo("a.png");
    }

    @Test
    void orderKeepsHowTheTotalWasMade() {
        Order order = buy(saveProduct("Sữa B", "b.png"), 2);

        Order saved = orderRepository.findById(order.getOrderId()).orElseThrow();
        assertThat(saved.getSubtotal()).isEqualByComparingTo("160000");
        assertThat(saved.getDiscountAmount()).isZero();
        assertThat(saved.getShippingFee()).isZero();
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("160000");
        assertThat(queryService.getTracking(buyer.getUserId()).order().get(0).totalAmount())
                .isEqualByComparingTo("160000");
    }

    private Order buy(Product product, int quantity) {
        PlaceOrderRequest request = new PlaceOrderRequest();
        request.setUserId(buyer.getUserId());
        request.setShipAddress("1 Lê Lợi");
        request.setItem(List.of(new OrderItemRequest(product.getProductId(), quantity)));
        Order order = orderService.placeOrder(request, PaymentMethod.COD, null);
        em.flush();
        em.clear();
        return order;
    }

    private Product saveProduct(String name, String image) {
        Product product = new Product();
        product.setName(name);
        product.setImages(image);
        product.setStatus(ProductStatus.IN_STOCK);
        product.setPrice(new BigDecimal("100000"));
        product.setSalePrice(new BigDecimal("80000"));
        product.setQuantity(10);
        em.persistAndFlush(product);
        InventoryTestSupport.syncLevels(jdbc);
        return product;
    }
}
