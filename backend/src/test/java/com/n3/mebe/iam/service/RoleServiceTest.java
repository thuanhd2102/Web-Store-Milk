package com.n3.mebe.iam.service;

import com.n3.mebe.iam.dto.RoleRequest;
import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.iam.repository.IIamPermissionRepository;
import com.n3.mebe.iam.repository.IIamRoleRepository;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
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
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static com.n3.mebe.iam.service.IamTestSupport.loginAs;
import static com.n3.mebe.iam.service.IamTestSupport.permission;
import static com.n3.mebe.iam.service.IamTestSupport.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock IIamRoleRepository roleRepository;
    @Mock IIamPermissionRepository permissionRepository;
    @Mock IIamUserRoleRepository userRoleRepository;
    @Mock IamAuditService audit;
    @Mock IamAuthorityService authorityService;

    RoleService service;

    @BeforeEach
    void setUp() {
        service = new RoleService(roleRepository, permissionRepository, userRoleRepository, new PrivilegeGuard(),
                audit, authorityService, Clock.fixed(Instant.parse("2026-12-19T00:00:00Z"), ZoneId.of("UTC")));
        lenient().when(roleRepository.save(any())).thenAnswer(inv -> {
            IamRole r = inv.getArgument(0);
            if (r.getRoleId() == null) r.setRoleId(100);
            return r;
        });
        lenient().when(roleRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(permissionRepository.findAllById(any())).thenAnswer(inv -> {
            Iterable<String> codes = inv.getArgument(0);
            return Stream.of("product:create", "product:update", "voucher:manage", "order:read:all")
                    .filter(c -> codes.toString().contains(c)).map(IamTestSupport::permission).toList();
        });
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void create_withPermissionsActorHas_savesAndAudits() {
        loginAs(1, "iam:role:manage", "product:create", "product:update");

        var res = service.create(new RoleRequest("kho_q1", " Nhân viên kho ", null,
                List.of("product:create", "product:update"), null));

        assertThat(res.code()).isEqualTo("KHO_Q1");
        assertThat(res.name()).isEqualTo("Nhân viên kho");
        assertThat(res.permissions()).containsExactly("product:create", "product:update");
        verify(audit).record(eq("ROLE_CREATE"), eq("ROLE"), eq(100), anyString());
    }

    @Test
    void create_grantingPermissionActorLacks_isEscalation() {
        loginAs(1, "iam:role:manage", "product:create");

        assertThatThrownBy(() -> service.create(new RoleRequest("KE_TOAN", "Kế toán", null,
                List.of("product:create", "voucher:manage"), null)))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_ESCALATION);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void superAdmin_canGrantAnything() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);

        var res = service.create(new RoleRequest("KE_TOAN", "Kế toán", null, List.of("voucher:manage"), null));

        assertThat(res.permissions()).containsExactly("voucher:manage");
    }

    @Test
    void create_unknownPermission_rejected() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);

        assertThatThrownBy(() -> service.create(new RoleRequest("X_ROLE", "X", null, List.of("does:not-exist"), null)))
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_NOT_FOUND);
    }

    @Test
    void create_invalidOrDuplicateCode_rejected() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        assertThatThrownBy(() -> service.create(new RoleRequest("1abc", "X", null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_CODE_INVALID);

        when(roleRepository.existsByCode("STAFF")).thenReturn(true);
        assertThatThrownBy(() -> service.create(new RoleRequest("staff", "X", null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_CODE_EXIST);
    }

    @Test
    void update_changesPermissions_auditsDiff_andEvictsCache() {
        loginAs(1, "iam:role:manage", "product:create", "product:update", "order:read:all");
        IamRole staff = role(2, "STAFF", true, false, "product:create", "order:read:all");
        when(roleRepository.findWithPermissionsByRoleId(2)).thenReturn(Optional.of(staff));

        var res = service.update(2, new RoleRequest(null, null, null, List.of("product:create", "product:update"), 0L));

        assertThat(res.permissions()).containsExactly("product:create", "product:update");
        verify(audit).record(eq("ROLE_UPDATE"), eq("ROLE"), eq(2),
                eq("permissions +[product:update] -[order:read:all]"));
        verify(authorityService).evictAll();
    }

    @Test
    void update_roleWithPermissionActorLacks_isEscalation() {
        // Người chỉ có iam:role:manage không được sửa (kể cả tước quyền) role mạnh hơn mình
        loginAs(1, "iam:role:manage");
        when(roleRepository.findWithPermissionsByRoleId(2)).thenReturn(Optional.of(role(2, "STAFF", true, false, "voucher:manage")));

        assertThatThrownBy(() -> service.update(2, new RoleRequest(null, null, null, List.of(), 0L)))
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_ESCALATION);
    }

    @Test
    void update_superAdminRole_requiresSuperAdmin() {
        loginAs(1, "iam:role:manage", "product:create");
        when(roleRepository.findWithPermissionsByRoleId(1)).thenReturn(Optional.of(role(1, "SUPER_ADMIN", true, true)));

        assertThatThrownBy(() -> service.update(1, new RoleRequest(null, "Boss", null, null, 0L)))
                .extracting("errorCode").isEqualTo(ErrorCode.PERMISSION_ESCALATION);
    }

    @Test
    void update_systemRoleCode_isProtected() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findWithPermissionsByRoleId(3)).thenReturn(Optional.of(role(3, "MEMBER", true, false)));

        assertThatThrownBy(() -> service.update(3, new RoleRequest("CUSTOMER", null, null, null, 0L)))
                .extracting("errorCode").isEqualTo(ErrorCode.ROLE_SYSTEM_PROTECTED);
    }

    @Test
    void update_staleVersion_conflict() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findWithPermissionsByRoleId(5)).thenReturn(Optional.of(role(5, "KHO", false, false)));

        assertThatThrownBy(() -> service.update(5, new RoleRequest(null, "Kho", null, null, 3L)))
                .extracting("errorCode").isEqualTo(ErrorCode.CONCURRENT_MODIFICATION);
    }

    @Test
    void delete_systemRole_protected_and_inUse_rejected() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        when(roleRepository.findWithPermissionsByRoleId(2)).thenReturn(Optional.of(role(2, "STAFF", true, false)));
        assertThatThrownBy(() -> service.delete(2)).extracting("errorCode").isEqualTo(ErrorCode.ROLE_SYSTEM_PROTECTED);

        when(roleRepository.findWithPermissionsByRoleId(5)).thenReturn(Optional.of(role(5, "KHO", false, false)));
        when(userRoleRepository.countByIdRoleId(5)).thenReturn(2L);
        assertThatThrownBy(() -> service.delete(5)).extracting("errorCode").isEqualTo(ErrorCode.ROLE_IN_USE);
        verify(roleRepository, never()).delete(any(IamRole.class));
    }

    @Test
    void delete_unusedCustomRole_deletesAndEvicts() {
        loginAs(1, IamAuthorityService.SUPER_ADMIN_AUTHORITY);
        IamRole kho = role(5, "KHO", false, false, "product:update");
        when(roleRepository.findWithPermissionsByRoleId(5)).thenReturn(Optional.of(kho));

        service.delete(5);

        verify(roleRepository).delete(kho);
        verify(authorityService).evictAll();
    }

    @SuppressWarnings("unused")
    private static IamPermission p(String code) {
        return permission(code);
    }
}
