package com.n3.mebe.iam.controller;

import jakarta.validation.Valid;
import com.n3.mebe.iam.dto.AuditResponse;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.iam.dto.PermissionGroupResponse;
import com.n3.mebe.iam.dto.RoleRequest;
import com.n3.mebe.iam.dto.RoleResponse;
import com.n3.mebe.iam.dto.UserRolesRequest;
import com.n3.mebe.iam.dto.UserRolesResponse;
import com.n3.mebe.iam.service.IamQueryService;
import com.n3.mebe.iam.service.RoleService;
import com.n3.mebe.iam.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API cho trang quản trị phân quyền (low-code): xem quyền, CRUD role, gán role, xem nhật ký. */
@RestController
@RequestMapping("/api/v1/iam")
@RequiredArgsConstructor
public class IamAdminController {

    private final RoleService roleService;
    private final UserRoleService userRoleService;
    private final IamQueryService queryService;

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('iam:role:read')")
    public List<PermissionGroupResponse> permissions() {
        return queryService.permissionGroups();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAuthority('iam:role:read')")
    public List<RoleResponse> roles() {
        return roleService.list();
    }

    @GetMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('iam:role:read')")
    public RoleResponse role(@PathVariable int roleId) {
        return roleService.get(roleId);
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('iam:role:manage')")
    public RoleResponse createRole(@Valid @RequestBody RoleRequest request) {
        return roleService.create(request);
    }

    @PutMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('iam:role:manage')")
    public RoleResponse updateRole(@PathVariable int roleId, @Valid @RequestBody RoleRequest request) {
        return roleService.update(roleId, request);
    }

    @DeleteMapping("/roles/{roleId}")
    @PreAuthorize("hasAuthority('iam:role:manage')")
    public String deleteRole(@PathVariable int roleId) {
        roleService.delete(roleId);
        return "Đã xoá vai trò";
    }

    /** Role của nhiều user: /users/roles?ids=1,2,3 */
    @GetMapping("/users/roles")
    @PreAuthorize("hasAuthority('iam:role:read')")
    public List<UserRolesResponse> usersRoles(@RequestParam List<Integer> ids) {
        return userRoleService.getRolesOf(ids);
    }

    @GetMapping("/users/{userId}/roles")
    @PreAuthorize("hasAuthority('iam:role:read')")
    public UserRolesResponse userRoles(@PathVariable int userId) {
        return userRoleService.getRoles(userId);
    }

    @PutMapping("/users/{userId}/roles")
    @PreAuthorize("hasAuthority('iam:user-role:assign')")
    public UserRolesResponse setUserRoles(@PathVariable int userId, @Valid @RequestBody UserRolesRequest request) {
        return userRoleService.setRoles(userId, request.roleIds());
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAuthority('iam:audit:read')")
    public PageResponse<AuditResponse> audit(@RequestParam(required = false) String targetType,
                                             @RequestParam(required = false) String targetId,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return queryService.audit(targetType, targetId, page, size);
    }
}
