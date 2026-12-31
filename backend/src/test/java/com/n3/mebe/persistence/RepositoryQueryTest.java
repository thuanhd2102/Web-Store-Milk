package com.n3.mebe.persistence;

import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.time.LocalDate;
import java.time.Instant;
import com.n3.mebe.catalog.entity.Category;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.entity.Review;
import com.n3.mebe.catalog.entity.SubCategory;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.repository.IReviewRepository;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.entity.OrderDetail;
import com.n3.mebe.order.entity.OrderStatus;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.user.entity.Address;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import com.n3.mebe.user.entity.UserRole;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm tra mapping JPA và số câu SQL thực tế (phát hiện N+1) trên H2 chế độ SQL Server.
 * Không cần Docker. Schema do Hibernate tạo từ entity (Flyway tắt trong test này).
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RepositoryQueryTest {

    @Autowired
    private TestEntityManager em;
    @Autowired
    private IOrderRepository orderRepository;
    @Autowired
    private com.n3.mebe.order.repository.IOrderDetailsRepository orderDetailsRepository;
    @Autowired
    private IProductRepository productRepository;
    @Autowired
    private IReviewRepository reviewRepository;
    @Autowired
    private IUserRepository userRepository;

    private Statistics statistics;

    @BeforeEach
    void setUp() {
        statistics = em.getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    }

    @Test
    void findWithDetailsByUserId_fetchesDetailsInOneQuery() {
        User user = persistUser("buyer");
        Product product = persistProduct("Sữa A");
        for (int i = 0; i < 2; i++) {
            Order order = persistOrder(user, "ORD-D" + i, OrderStatus.PROCESSING);
            persistDetail(order, product);
            persistDetail(order, product);
        }
        startCounting();

        List<Order> orders = orderRepository.findWithDetailsByUserId(user.getUserId());
        orders.forEach(o -> o.getOrderDetails().forEach(OrderDetail::getProductName));

        assertThat(orders).hasSize(2); // DISTINCT: không bị nhân bản theo số chi tiết
        assertThat(orders.get(0).getOrderDetails()).hasSize(2);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void reviewsByProduct_loadUserWithEntityGraph() {
        Product product = persistProduct("Bỉm B");
        for (int i = 0; i < 3; i++) {
            Review review = new Review();
            review.setUser(persistUser("reviewer" + i));
            review.setProduct(product);
            review.setComment("ok");
            em.persist(review);
        }
        startCounting();

        List<Review> reviews = reviewRepository.findByProductProductId(product.getProductId());
        reviews.forEach(r -> r.getUser().getFirstName());

        assertThat(reviews).hasSize(3);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void productFindAll_loadsSubCategoryAndCategory() {
        persistProduct("P1");
        persistProduct("P2");
        startCounting();

        List<Product> products = productRepository.findAll();
        products.forEach(p -> p.getSubCategory().getCategory().getName());

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void productSearch_pagesInOneQueryPlusCount() {
        persistProduct("Sữa A");
        persistProduct("sữa B");
        persistProduct("Bỉm C");
        startCounting();

        Page<Product> page = productRepository.search("SỮA", PageRequest.of(0, 1, Sort.by("productId")));
        page.forEach(p -> p.getSubCategory().getCategory().getName());

        assertThat(page.getContent()).extracting(Product::getName).containsExactly("Sữa A");
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
        assertThat(productRepository.search("", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(3);
    }

    @Test
    void userSearch_byTextAndRole() {
        User admin = persistUser("boss");
        admin.setRole(UserRole.ADMIN);
        User member = persistUser("mai");
        member.setRole(UserRole.MEMBER);
        User nameless = persistUser("noname"); // khách chỉ có email
        nameless.setFirstName(null);
        em.flush();

        assertThat(userRepository.search("", null, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(3);
        assertThat(userRepository.search("", UserRole.MEMBER, PageRequest.of(0, 10))).containsExactly(member);
        assertThat(userRepository.search("NONAME@", null, PageRequest.of(0, 10))).containsExactly(nameless);
        assertThat(userRepository.search("mai", UserRole.ADMIN, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void userAddresses_areBatchFetched() {
        for (int i = 0; i < 5; i++) {
            User user = persistUser("addr" + i);
            Address address = new Address();
            address.setUser(user);
            address.setAddress("Số " + i);
            em.persist(address);
        }
        startCounting();

        List<User> users = userRepository.findAll();
        users.forEach(u -> u.getListAddress().size());

        // 1 query user + 1 query IN (...) cho tất cả address (thay vì 1 + 5)
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void enumConverter_storesVietnameseLabel() {
        User user = persistUser("enum");
        Order order = persistOrder(user, "ORD-ENUM", OrderStatus.CANCELLED);
        em.clear();

        Object raw = em.getEntityManager()
                .createNativeQuery("SELECT [status] FROM [order] WHERE order_id = " + order.getOrderId())
                .getSingleResult();
        Order reloaded = orderRepository.findById(order.getOrderId()).orElseThrow();

        assertThat(raw).isEqualTo("Đã hủy");
        assertThat(reloaded.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(userRepository.findById(user.getUserId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    /** Instant ghi xuống DB theo giờ của JVM, như java.util.Date trước đây, để không lệch với dữ liệu cũ. */
    @Test
    void instant_isStoredInJvmTimeZone_andBirthDateHasNoTime() {
        Instant time = Instant.parse("2026-03-05T20:30:00Z");
        User user = persistUser("time");
        user.setCreateAt(time);
        user.setBirthOfDate(LocalDate.of(2000, 2, 29));
        em.flush();
        em.clear();

        Object raw = em.getEntityManager().createNativeQuery(
                "SELECT CAST(created_at AS VARCHAR(16)) FROM [user] WHERE user_id = " + user.getUserId()).getSingleResult();
        User reloaded = userRepository.findById(user.getUserId()).orElseThrow();

        assertThat(raw).isEqualTo(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(time));
        assertThat(reloaded.getCreateAt()).isEqualTo(time);
        assertThat(reloaded.getBirthOfDate()).isEqualTo("2000-02-29");
    }

    /** Số câu SQL không được tăng theo số khách hay số món. */
    @Test
    void readingOrders_costsAFixedNumberOfQueries() {
        for (int i = 0; i < 5; i++) {
            User user = persistUser("khach" + i);
            Address address = new Address();
            address.setUser(user);
            address.setAddress("Số " + i);
            em.persist(address);
            Order order = persistOrder(user, "ORD-Q" + i, OrderStatus.PROCESSING);
            for (int k = 0; k < 4; k++) persistDetail(order, persistProduct("Món " + i + k));
        }
        Order first = orderRepository.findByOrderCode("ORD-Q0");
        int orderId = first.getOrderId();
        int userId = first.getUserId();
        var queries = orderQueries();

        startCounting();
        queries.getOrdersPage(0, 20);
        long page = statistics.getPrepareStatementCount();
        startCounting();
        queries.getOrderDetailsById(orderId);
        long details = statistics.getPrepareStatementCount();
        startCounting();
        queries.getTracking(userId);
        long tracking = statistics.getPrepareStatementCount();

        assertThat(page).isEqualTo(1);
        assertThat(details).isEqualTo(2);
        assertThat(tracking).isEqualTo(1);
    }

    private com.n3.mebe.order.service.impl.OrderQueryService orderQueries() {
        return new com.n3.mebe.order.service.impl.OrderQueryService(orderRepository, orderDetailsRepository,
                new com.n3.mebe.order.mapper.OrderMapper(),
                new com.n3.mebe.order.mapper.OrderDetailsMapper());
    }

    private void startCounting() {
        em.flush();
        em.clear();
        statistics.clear();
    }

    private User persistUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setFirstName("First " + username);
        user.setEmail(username + "@example.com");
        user.setStatus(UserStatus.ACTIVE);
        return em.persist(user);
    }

    private Order persistOrder(User user, String code, OrderStatus status) {
        Order order = new Order();
        order.setUserId(user.getUserId());
        order.setOrderCode(code);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("100000"));
        return em.persist(order);
    }

    private void persistDetail(Order order, Product product) {
        OrderDetail detail = new OrderDetail();
        detail.setOrder(order);
        detail.setProductId(product.getProductId());
        detail.setProductName(product.getName());
        detail.setQuantity(1);
        detail.setPrice(new BigDecimal("50000"));
        em.persist(detail);
    }

    private Product persistProduct(String name) {
        Category category = new Category();
        category.setName("Cat " + name);
        em.persist(category);

        SubCategory subCategory = new SubCategory();
        subCategory.setCategory(category);
        subCategory.setName("Sub " + name);
        em.persist(subCategory);

        Product product = new Product();
        product.setSubCategory(subCategory);
        product.setName(name);
        product.setStatus(ProductStatus.IN_STOCK);
        product.setPrice(new BigDecimal("50000"));
        return em.persist(product);
    }
}
