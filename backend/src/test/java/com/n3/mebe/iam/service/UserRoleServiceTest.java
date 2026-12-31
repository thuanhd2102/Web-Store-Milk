package com.n3.mebe.iam.service;

import com.n3.mebe.user.api.UserInfo;
import com.n3.mebe.user.api.UserApi;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamRoleRepository;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.api.UserRole;
import com.n3.mebe.user.api.UserStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.n3.mebe.iam.service.IamTestSupport.loginAs;
import static com.n3.mebe.iam.service.IamTestSupport.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceTest {

    @Mock IIamUserRoleRepository userRoleRepository;
    @Mock IIamRoleRepository roleRepository;
    @Mock UserApi users;
    @Mock IamAuditService audit;
    @Mock IamAuthorityService authorityService;

    UserRoleService service;

    final IamRole superAdmin = role(1, "SUPER_ADMIN", true, true);
    final IamRole staff = role(2, "STAFF", true, false, "product:update", "order:read:all");
    final IamRole member = role(3, "MEMBER", true, false, "order:read:own");

    @BeforeEach
    void setUp() {
        service = new UserRoleService(userRoleRepository, roleRepository, users, new PrivilegeGuard(),
                audit, authorityService, Clock.fixed(Instant.parse("2026-12-19T00:00:00Z"), ZoneId.of("UTC")));
        lenient().when(users.findById(org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(java.util.Optional.of(new UserInfo(5, "u", "u@mail.com", "A", "B", null, null, UserStatus.ACTIVE)));
        lenient().when(roleRepository.findWithPermissionsByRoleId(any())).thenAnswer(inv -> Optional.of(
                List.of(superAdmin, staff, member).stream().filter(r -> r.getRoleId().equals(inv.getArgument(0)))
                        .findFirst().orElseThrow()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private IamUserRole link(int userId, IamRole role) {
        return IamUserRole.of(userId, role, null, LocalDateTime.now());
    }

    @Test
    void setRoles_replacesAndAudits() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(staff, member));
        when(userRoleRepository.findByUserId(9)).thenReturn(List.of(link(9, member)));

        var res = service.setRoles(9, List.of(2, 3));

        assertThat(res.roles()).extracting("code").containsExactly("STAFF", "MEMBER");
        verify(userRoleRepository).saveAll(anyIterable());
        verify(audit).record("USER_ROLES_SET", "USER", 9, "roles: [MEMBER] -> [MEMBER, STAFF]");
        verify(authorityService).evictUser(9);
    }

    @Test
    void setRoles_unknownRole_rejected() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(staff));

        assertThatThrownBy(() -> service.setRoles(9, List.of(2, 99)))
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_NOT_FOUND);
    }

    @Test
    void assigningSuperAdmin_requiresSuperAdmin() {
        loginAs(5, "iam:user-role:assign", "product:update", "order:read:all");
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(superAdmin));
        when(userRoleRepository.findByUserId(9)).thenReturn(List.of());

        assertThatThrownBy(() -> service.setRoles(9, List.of(1)))
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_ESCALATION);
        verify(userRoleRepository, never()).saveAll(anyIterable());
    }

    @Test
    void assigningRoleWithPermissionsActorLacks_isEscalation() {
        loginAs(5, "iam:user-role:assign", "product:update");  // thiếu order:read:all của STAFF
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(staff));
        when(userRoleRepository.findByUserId(9)).thenReturn(List.of());

        assertThatThrownBy(() -> service.setRoles(9, List.of(2)))
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_ESCALATION);
    }

    @Test
    void removingTheLastActiveSuperAdmin_isBlocked() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(member));
        when(userRoleRepository.findByUserId(1)).thenReturn(List.of(link(1, superAdmin)));
        when(userRoleRepository.countActiveSuperAdminsExcept(1, UserStatus.BANNED)).thenReturn(0L);

        assertThatThrownBy(() -> service.setRoles(1, List.of(3)))
                .extracting("errorCode").isEqualTo(ErrorCode.LAST_SUPER_ADMIN);
    }

    @Test
    void removingSuperAdmin_allowedWhenAnotherExists() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findAllWithPermissionsByRoleIdIn(any())).thenReturn(List.of(member));
        when(userRoleRepository.findByUserId(1)).thenReturn(List.of(link(1, superAdmin)));
        when(userRoleRepository.countActiveSuperAdminsExcept(1, UserStatus.BANNED)).thenReturn(1L);

        service.setRoles(1, List.of(3));

        verify(userRoleRepository).saveAll(anyIterable());
    }

    @Test
    void rolesOfManyUsers_includesUsersWithoutRole() {
        when(userRoleRepository.findByUserIds(any())).thenReturn(List.of(link(5, member), link(5, staff)));

        var result = service.getRolesOf(List.of(5, 6));

        assertThat(result.get(0).roles()).extracting("code").containsExactly("STAFF", "MEMBER");
        assertThat(result.get(1).userId()).isEqualTo(6);
        assertThat(result.get(1).roles()).isEmpty();
    }

    @Test
    void disablingSuperAdmin_requiresSuperAdminActor() {
        loginAs(2, "user:ban");
        when(userRoleRepository.findByUserId(1)).thenReturn(List.of(link(1, superAdmin)));

        assertThatThrownBy(() -> service.requireCanDisable(1))
                .hasMessage(ErrorCode.PERMISSION_ESCALATION.getMessage());
    }

    @Test
    void disablingLastSuperAdmin_isBlocked_butAllowedWhenAnotherExists() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(userRoleRepository.findByUserId(1)).thenReturn(List.of(link(1, superAdmin)));
        when(userRoleRepository.countActiveSuperAdminsExcept(1, UserStatus.BANNED)).thenReturn(0L, 1L);

        assertThatThrownBy(() -> service.requireCanDisable(1)).hasMessage(ErrorCode.LAST_SUPER_ADMIN.getMessage());
        service.requireCanDisable(1);
    }

    @Test
    void disablingNormalUser_isAllowed() {
        loginAs(2, "user:ban");
        when(userRoleRepository.findByUserId(5)).thenReturn(List.of(link(5, member)));
        service.requireCanDisable(5);
    }

    @Test
    void changingCredentials_ofStrongerUser_isBlocked() {
        loginAs(2, "user:update:all", "product:update");
        when(userRoleRepository.findByUserId(1)).thenReturn(List.of(link(1, superAdmin)));
        when(userRoleRepository.findByUserId(4)).thenReturn(List.of(link(4, staff)));

        assertThatThrownBy(() -> service.requireCanChangeCredentials(1)).hasMessage(ErrorCode.TARGET_HAS_MORE_ACCESS.getMessage());
        assertThatThrownBy(() -> service.requireCanChangeCredentials(4)).hasMessage(ErrorCode.TARGET_HAS_MORE_ACCESS.getMessage());
    }

    @Test
    void changingCredentials_ofCustomerOrSelfOrWeakerUser_isAllowed() {
        lenient().when(userRoleRepository.findByUserId(2)).thenReturn(List.of(link(2, superAdmin)));
        when(userRoleRepository.findByUserId(4)).thenReturn(List.of(link(4, staff)));
        when(userRoleRepository.findByUserId(5)).thenReturn(List.of(link(5, member)));
        loginAs(2, "user:update:all", "product:update", "order:read:all");

        service.requireCanChangeCredentials(2);
        service.requireCanChangeCredentials(4);
        service.requireCanChangeCredentials(5);
    }

    @Test
    void newUser_getsDefaultRoleFromLegacyColumn_withoutActorChecks() {
        // Đăng ký tài khoản: không có ai đăng nhập
        when(userRoleRepository.existsByIdUserId(9)).thenReturn(false);
        when(roleRepository.findByCode("MEMBER")).thenReturn(Optional.of(member));

        service.assignDefaultIfMissing(9, UserRole.MEMBER);

        verify(userRoleRepository).save(any(IamUserRole.class));
        verify(audit).record(eq("USER_ROLE_DEFAULT"), eq("USER"), eq(9), anyString());
    }

    @Test
    void newUser_alreadyHasRoles_untouched() {
        when(userRoleRepository.existsByIdUserId(9)).thenReturn(true);

        service.assignDefaultIfMissing(9, UserRole.MEMBER);

        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void legacyRoleChange_syncsIamRoles() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findByCode("STAFF")).thenReturn(Optional.of(staff));
        when(userRoleRepository.findByUserId(9)).thenReturn(List.of(link(9, member)));

        service.syncFromLegacy(9, UserRole.STAFF);

        verify(audit).record("USER_ROLE_LEGACY_SYNC", "USER", 9, "roles: [MEMBER] -> [STAFF]");
    }
}
