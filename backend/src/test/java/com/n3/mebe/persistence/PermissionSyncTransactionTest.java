package com.n3.mebe.persistence;

import com.n3.mebe.iam.repository.IIamPermissionRepository;
import com.n3.mebe.iam.service.IamAuthorityService;
import com.n3.mebe.iam.service.PermissionCatalog;
import com.n3.mebe.iam.service.PermissionSyncService;
import com.n3.mebe.order.OrderPermissions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;

/**
 * Đồng bộ quyền lúc khởi động phải trọn vẹn hoặc không gì cả. Gọi qua run() như Spring Boot gọi, và không để test
 * tự mở transaction, nếu không lỗi "gọi hàm cùng class" sẽ bị che mất.
 */
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:mebe_sync;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.show-sql=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({PermissionSyncService.class, PermissionSyncTransactionTest.Config.class})
class PermissionSyncTransactionTest {

    static class Config {
        @Bean
        PermissionCatalog catalog() {
            return new PermissionCatalog(List.of(new OrderPermissions()));
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired ApplicationRunner startup;
    @Autowired IIamPermissionRepository permissions;
    @MockitoBean IamAuthorityService authority;

    @Test
    void failureHalfway_leavesNothingBehind() {
        permissions.deleteAllInBatch(); // lúc context khởi động, Spring đã chạy run() một lần
        doThrow(new IllegalStateException("Redis chết")).when(authority).evictAll();

        assertThatThrownBy(() -> startup.run(null)).hasMessage("Redis chết");

        assertThat(permissions.count()).isZero();
    }
}
