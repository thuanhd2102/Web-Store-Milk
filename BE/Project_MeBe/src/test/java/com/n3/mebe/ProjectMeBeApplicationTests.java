package com.n3.mebe;

import com.n3.mebe.catalog.service.IProductService;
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
import org.testcontainers.containers.MSSQLServerContainer;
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
class ProjectMeBeApplicationTests {

    @Container
    @ServiceConnection
    static MSSQLServerContainer<?> sqlServer =
            new MSSQLServerContainer<>("mcr.microsoft.com/mssql/server:2019-latest").acceptLicense();

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads_andFlywayCreatesSchemaWithSeedData() {
        Integer categories = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM category", Integer.class);
        Integer products = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM product", Integer.class);

        assertThat(categories).isEqualTo(3);
        assertThat(products).isPositive();
    }

    @Autowired
    private IProductService productService;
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

        tx.executeWithoutResult(s -> productService.reserveStock(Map.of(id, 2)));
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, id))
                .isEqualTo(quantity - 2);
        assertThat(jdbcTemplate.queryForObject("SELECT [version] FROM product WHERE product_id = ?", Long.class, id))
                .isGreaterThan(version);

        tx.executeWithoutResult(s -> productService.releaseStock(id, 2));
        assertThat(jdbcTemplate.queryForObject("SELECT quantity FROM product WHERE product_id = ?", Integer.class, id))
                .isEqualTo(quantity);
    }
}
