package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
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

    @Mock IUserRepository userRepository;
    @Mock IIamUserRoleRepository userRoleRepository;

    IamAuthorityService service;

    @BeforeEach
    void setUp() {
        var catalog = new PermissionCatalog(List.of(PermissionCatalogTest.provider("x", "x:a", "x:b:own")));
        service = new IamAuthorityService(userRepository, userRoleRepository, catalog, new ConcurrentMapCacheManager());
    }

    private static User user(UserStatus status) {
        User u = new User();
        u.setUsername("u");
        u.setStatus(status);
        return u;
    }

    @Test
    void normalUser_getsPermissionsOfRoles_plusRoleAuthority() {
        when(userRepository.findById(5)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(5))
                .thenReturn(List.of(IamUserRole.of(5, role(2, "STAFF", true, false), null, LocalDateTime.now())));
        when(userRoleRepository.findPermissionCodesByUserId(5)).thenReturn(List.of("x:a"));

        var access = service.resolve(5);

        assertThat(access.active()).isTrue();
        assertThat(access.authorities()).containsExactlyInAnyOrder("ROLE_STAFF", "x:a");
    }

    @Test
    void superAdmin_getsEveryDeclaredPermission() {
        when(userRepository.findById(1)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(1))
                .thenReturn(List.of(IamUserRole.of(1, role(1, "SUPER_ADMIN", true, true), null, LocalDateTime.now())));

        var access = service.resolve(1);

        assertThat(access.authorities())
                .containsExactlyInAnyOrder("ROLE_SUPER_ADMIN", "x:a", "x:b:own");
    }

    @Test
    void bannedOrMissingUser_isInactive() {
        when(userRepository.findById(5)).thenReturn(Optional.of(user(UserStatus.BANNED)));
        when(userRepository.findById(6)).thenReturn(Optional.empty());

        assertThat(service.resolve(5).active()).isFalse();
        assertThat(service.resolve(6).active()).isFalse();
    }

    @Test
    void userWithoutRoles_isAuthenticatedWithoutPermissions() {
        when(userRepository.findById(5)).thenReturn(Optional.of(user(UserStatus.ACTIVE)));
        when(userRoleRepository.findByUserId(5)).thenReturn(List.of());

        var access = service.resolve(5);

        assertThat(access.active()).isTrue();
        assertThat(access.authorities()).isEmpty();
    }
}
