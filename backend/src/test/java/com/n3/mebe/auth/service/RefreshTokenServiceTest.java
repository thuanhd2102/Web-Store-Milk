package com.n3.mebe.auth.service;

import com.n3.mebe.auth.repository.IRefreshTokenRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:refresh;MODE=MSSQLServer;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(RefreshTokenService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED) // transaction thật: phải thấy được việc thu hồi có commit không
class RefreshTokenServiceTest {

    @Autowired RefreshTokenService service;
    @Autowired IRefreshTokenRepository repository;
    @MockitoBean Clock clock;

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.instant()).thenAnswer(i -> now);
    }

    @Test
    void rotate_givesNewToken_withoutExtendingTheSession() {
        String first = service.issue(7).raw();
        now = now.plus(Duration.ofDays(10));

        var second = service.rotate(first);

        assertThat(second.userId()).isEqualTo(7);
        assertThat(second.raw()).isNotEqualTo(first);
        assertThat(second.maxAge()).isEqualTo(Duration.ofDays(20));
        assertThat(repository.findAll()).noneMatch(t -> t.getTokenHash().equals(first) || t.getTokenHash().equals(second.raw()));
    }

    @Test
    void twoTabsRefreshingTogether_bothStayLoggedIn() {
        String token = service.issue(7).raw();
        String tab1 = service.rotate(token).raw();
        now = now.plusSeconds(5);
        String tab2 = service.rotate(token).raw();

        service.rotate(tab1);
        service.rotate(tab2);
    }

    @Test
    void stolenToken_usedAgainLater_killsTheWholeSession() {
        String stolen = service.issue(7).raw();
        String current = service.rotate(stolen).raw();
        String otherDevice = service.issue(7).raw();
        now = now.plusSeconds(60);

        assertExpired(stolen);
        assertExpired(current);
        service.rotate(otherDevice); // thiết bị khác không bị ảnh hưởng
    }

    @Test
    void logout_and_logoutEverywhere() {
        String phone = service.issue(7).raw();
        String laptop = service.issue(7).raw();
        String someoneElse = service.issue(8).raw();

        service.revoke(phone);
        assertExpired(phone);
        service.revokeAllOfUser(7);
        assertExpired(laptop);
        service.rotate(someoneElse);
    }

    @Test
    void unknownAndExpiredTokens_areRefused_andExpiredOnesCleanedUp() {
        assertExpired("bịa");
        String old = service.issue(7).raw();
        now = now.plus(Duration.ofDays(31));
        assertExpired(old);

        service.deleteExpired();
        assertThat(repository.count()).isZero();
    }

    private void assertExpired(String raw) {
        assertThatThrownBy(() -> service.rotate(raw)).isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.SESSION_EXPIRED);
    }
}
