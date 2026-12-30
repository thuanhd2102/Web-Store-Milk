package com.n3.mebe.shared.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccessGuardTest {

    /** order 10 thuộc user 1, order 20 thuộc user 2, order 30 của khách vãng lai. */
    private final AccessGuard guard = new AccessGuard(List.of(new OwnershipResolver() {
        final Map<Integer, Integer> owners = Map.of(10, 1, 20, 2);
        public String resourceType() { return "order"; }
        public Optional<Integer> ownerOf(Object id) { return Optional.ofNullable(owners.get((Integer) id)); }
    }));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void login(int userId, String... authorities) {
        var auth = new UsernamePasswordAuthenticationToken(new AuthenticatedUser(userId, "u" + userId), null,
                Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void own_allowsOnlyOwner() {
        login(1, "order:read:own");

        assertThat(guard.can("order:read", "order", 10)).isTrue();
        assertThat(guard.can("order:read", "order", 20)).isFalse();
        assertThat(guard.can("order:read", "order", 30)).isFalse();
    }

    @Test
    void all_allowsAnything() {
        login(3, "order:read:all");

        assertThat(guard.can("order:read", "order", 20)).isTrue();
        assertThat(guard.can("order:read", "order", 30)).isTrue();
    }

    @Test
    void noPermission_deniedEvenForOwner() {
        login(1);

        assertThat(guard.can("order:read", "order", 10)).isFalse();
    }

    @Test
    void anonymous_denied() {
        assertThat(guard.can("order:read", "order", 10)).isFalse();
        assertThat(guard.isSelf(1)).isFalse();
    }

    @Test
    void selfOrPermission() {
        login(5, "user:read:all");
        assertThat(guard.isSelfOr(99, "user:read:all")).isTrue();

        login(5);
        assertThat(guard.isSelfOr(5, "user:read:all")).isTrue();
        assertThat(guard.isSelfOr(6, "user:read:all")).isFalse();
        assertThat(guard.isSelfUsernameOr("U5", "user:read:all")).isTrue();
    }

    @Test
    void unknownResourceType_isProgrammingError() {
        login(1, "review:manage:own");

        assertThatThrownBy(() -> guard.can("review:manage", "review", 1)).isInstanceOf(IllegalStateException.class);
    }
}
