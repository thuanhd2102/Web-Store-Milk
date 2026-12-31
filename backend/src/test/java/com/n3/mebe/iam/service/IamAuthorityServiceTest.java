package com.n3.mebe.iam.service;

import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.user.api.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.n3.mebe.iam.service.IamTestSupport.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IamAuthorityServiceTest {

    @Mock UserApi users;
    @Mock IIamUserRoleRepository userRoleRepository;

    IamAuthorityService service;

    @BeforeEach
    void setUp() {
        var catalog = new PermissionCatalog(List.of(PermissionCatalogTest.provider("x", "x:a", "x:b:own")));
        service = new IamAuthorityService(users, userRoleRepository, catalog, new ConcurrentMapCacheManager());
    }

    private static UserInfo user(UserStatus status) {
        return new UserInfo(5, "u", "u@mail.com", "A", "B", null, null, status);
    }

    @Test
    void normalUser_getsPermissionsOfRoles_plusRoleAuthority() {
        when(users.findById(5)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(5))
                .thenReturn(List.of(IamUserRole.of(5, role(2, "STAFF", true, false), null, LocalDateTime.now())));
        when(userRoleRepository.findPermissionCodesByUserId(5)).thenReturn(List.of("x:a"));

        var access = service.resolve(5);

        assertThat(access.active()).isTrue();
        assertThat(access.authorities()).containsExactlyInAnyOrder("ROLE_STAFF", "x:a");
    }

    @Test
    void superAdmin_getsEveryDeclaredPermission() {
        when(users.findById(1)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(1))
                .thenReturn(List.of(IamUserRole.of(1, role(1, "SUPER_ADMIN", true, true), null, LocalDateTime.now())));

        var access = service.resolve(1);

        assertThat(access.authorities())
                .containsExactlyInAnyOrder("ROLE_SUPER_ADMIN", "x:a", "x:b:own");
    }

    @Test
    void bannedOrMissingUser_isInactive() {
        when(users.findById(5)).thenReturn(Optional.of(user(UserStatus.BANNED)));
        when(users.findById(6)).thenReturn(Optional.empty());

        assertThat(service.resolve(5).active()).isFalse();
        assertThat(service.resolve(6).active()).isFalse();
    }

    @Test
    void userWithoutRoles_isAuthenticatedWithoutPermissions() {
        when(users.findById(5)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(5)).thenReturn(List.of());

        var access = service.resolve(5);

        assertThat(access.active()).isTrue();
        assertThat(access.authorities()).isEmpty();
    }
}
