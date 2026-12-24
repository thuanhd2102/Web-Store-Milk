package com.n3.mebe.persistence;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.service.impl.ProductService;
import com.n3.mebe.shared.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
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
@Transactional(propagation = Propagation.NOT_SUPPORTED) // mỗi bước tự mở transaction, không bọc cả test
class StockConcurrencyTest {

    @Autowired
    private IProductRepository productRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private ProductService productService;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        productService = new ProductService(productRepository, null, null, null, null, null);
        productRepository.deleteAll();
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
                        tx.executeWithoutResult(s -> productService.reserveStock(Map.of(productId, 1)));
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

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> productService.reserveStock(items)))
                .isInstanceOf(AppException.class);

        assertThat(productRepository.findById(p1).orElseThrow().getQuantity()).isEqualTo(5);
        assertThat(productRepository.findById(p2).orElseThrow().getQuantity()).isEqualTo(1);
    }

    @Test
    void releaseStock_restocksAndMarksInStock() {
        int productId = saveProduct(1).getProductId();
        tx.executeWithoutResult(s -> productService.reserveStock(Map.of(productId, 1)));

        tx.executeWithoutResult(s -> productService.releaseStock(productId, 1));

        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.getQuantity()).isEqualTo(1);
        assertThat(product.getTotalSold()).isZero();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.IN_STOCK);
    }

    @Test
    void staleProductEdit_afterStockChanged_isRejectedByVersion() {
        Product stale = saveProduct(10); // admin mở form sửa sản phẩm với bản này
        tx.executeWithoutResult(s -> productService.reserveStock(Map.of(stale.getProductId(), 3)));

        stale.setQuantity(100); // admin lưu, vẫn giữ version cũ

        assertThatThrownBy(() -> productRepository.save(stale))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(productRepository.findById(stale.getProductId()).orElseThrow().getQuantity()).isEqualTo(7);
    }

    private Product saveProduct(int quantity) {
        Product p = new Product();
        p.setName("Sữa " + System.nanoTime());
        p.setPrice(new BigDecimal("100000"));
        p.setQuantity(quantity);
        p.setStatus(ProductStatus.IN_STOCK);
        return productRepository.save(p);
    }
}
