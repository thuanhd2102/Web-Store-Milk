package com.n3.mebe.shared.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.shared.exception.AppException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotencyTokenFactoryTest {

    private static final String KEY = "3f1b9c1e-0000-4000-8000-000000000001";

    private final IdempotencyTokenFactory factory = new IdempotencyTokenFactory(new ObjectMapper());

    @Test
    void noKey_meansNoToken() {
        assertThat(factory.create(null, 1, Map.of())).isEmpty();
        assertThat(factory.create(" ", 1, Map.of())).isEmpty();
    }

    @Test
    void sameInput_sameToken_butScopedByUser() {
        IdempotencyToken token = factory.create(KEY, 1, Map.of("a", 1)).orElseThrow();

        assertThat(factory.create(KEY, 1, Map.of("a", 1))).contains(token);
        assertThat(factory.create(KEY, 2, Map.of("a", 1)).orElseThrow().key()).isNotEqualTo(token.key());
        assertThat(factory.create(KEY, null, Map.of("a", 1)).orElseThrow().key()).isNotEqualTo(token.key());
        assertThat(factory.create(KEY, 1, Map.of("a", 2)).orElseThrow().fingerprint()).isNotEqualTo(token.fingerprint());
    }

    @Test
    void malformedKey_isRejected() {
        assertThatThrownBy(() -> factory.create("ngắn", 1, Map.of())).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> factory.create("x".repeat(101), 1, Map.of())).isInstanceOf(AppException.class);
    }
}
