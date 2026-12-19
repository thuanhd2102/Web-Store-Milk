package com.n3.mebe.iam.service;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PermissionCatalogTest {

    static PermissionProvider provider(String module, String... codes) {
        return new PermissionProvider() {
            public String module() { return module; }
            public String moduleName() { return module.toUpperCase(); }
            public List<PermissionDefinition> permissions() {
                return java.util.Arrays.stream(codes).map(c -> PermissionDefinition.of(c, c, c)).toList();
            }
        };
    }

    @Test
    void collectsCodesFromAllProviders_andDerivesScope() {
        var catalog = new PermissionCatalog(List.of(provider("a", "a:read:own", "a:read:all"), provider("b", "b:manage")));

        assertThat(catalog.codes()).containsExactly("a:read:own", "a:read:all", "b:manage");
        assertThat(catalog.entries().get(0).definition().scope()).isEqualTo("own");
        assertThat(catalog.entries().get(2).definition().scope()).isNull();
    }

    @Test
    void duplicateCodeAcrossModules_failsFast() {
        assertThatThrownBy(() -> new PermissionCatalog(List.of(provider("a", "x:read"), provider("b", "x:read"))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("x:read");
    }

    @Test
    void invalidCode_failsFast() {
        assertThatThrownBy(() -> new PermissionCatalog(List.of(provider("a", "Product Create"))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PermissionCatalog(List.of(provider("a", "product"))))
                .isInstanceOf(IllegalStateException.class);
    }
}
