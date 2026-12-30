package com.n3.mebe.iam.service;

import com.n3.mebe.iam.dto.RoleRequest;
import com.n3.mebe.iam.dto.RoleResponse;
import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.iam.repository.IIamPermissionRepository;
import com.n3.mebe.iam.repository.IIamRoleRepository;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** CRUD role và chọn quyền cho role. Mọi thay đổi: kiểm tra leo thang đặc quyền, ghi audit, xoá cache quyền. */
@Service
@RequiredArgsConstructor
public class RoleService {

    static final Pattern ROLE_CODE = Pattern.compile("^[A-Z][A-Z0-9_]{1,49}$");

    private final IIamRoleRepository roleRepository;
    private final IIamPermissionRepository permissionRepository;
    private final IIamUserRoleRepository userRoleRepository;
    private final PrivilegeGuard guard;
    private final IamAuditService audit;
    private final IamAuthorityService authorityService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<RoleResponse> list() {
        return roleRepository.findAllByOrderByRoleIdAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RoleResponse get(int roleId) {
        return toResponse(load(roleId));
    }

    @Transactional
    public RoleResponse create(RoleRequest request) {
        String code = normalizeCode(request.code());
        if (roleRepository.existsByCode(code)) throw new AppException(ErrorCode.ROLE_CODE_EXIST);
        Set<IamPermission> permissions = resolvePermissions(request.permissions());
        guard.requireCoversCodes(codesOf(permissions));

        IamRole role = new IamRole();
        role.setCode(code);
        role.setName(requireName(request.name()));
        role.setDescription(trimToNull(request.description()));
        role.setPermissions(permissions);
        role.setCreatedAt(LocalDateTime.now(clock));
        role = roleRepository.save(role);

        audit.record("ROLE_CREATE", IamAuditService.TARGET_ROLE, role.getRoleId(),
                "code=" + code + "; permissions=" + codesOf(permissions));
        return toResponse(role);
    }

    @Transactional
    public RoleResponse update(int roleId, RoleRequest request) {
        IamRole role = load(roleId);
        if (request.version() != null && !request.version().equals(role.getVersion())) {
            throw new AppException(ErrorCode.CONCURRENT_MODIFICATION);
        }
        guard.requireCovers(role);
        List<String> changes = new ArrayList<>();

        if (StringUtils.hasText(request.code())) {
            String code = normalizeCode(request.code());
            if (!code.equals(role.getCode())) {
                if (role.isSystem()) throw new AppException(ErrorCode.ROLE_SYSTEM_PROTECTED);
                if (roleRepository.existsByCode(code)) throw new AppException(ErrorCode.ROLE_CODE_EXIST);
                changes.add("code: " + role.getCode() + " -> " + code);
                role.setCode(code);
            }
        }
        if (request.name() != null) {
            String name = requireName(request.name());
            if (!name.equals(role.getName())) {
                changes.add("name: " + role.getName() + " -> " + name);
                role.setName(name);
            }
        }
        if (request.description() != null) {
            String description = trimToNull(request.description());
            if (!Objects.equals(description, role.getDescription())) {
                changes.add("description changed");
                role.setDescription(description);
            }
        }
        // Role super admin tự có mọi quyền: danh sách quyền gửi lên bị bỏ qua.
        if (request.permissions() != null && !role.isSuperAdmin()) {
            Set<IamPermission> next = resolvePermissions(request.permissions());
            Set<String> before = codesOf(role.getPermissions());
            Set<String> after = codesOf(next);
            guard.requireCoversCodes(after);
            if (!before.equals(after)) {
                Set<String> added = new TreeSet<>(after);
                added.removeAll(before);
                Set<String> removed = new TreeSet<>(before);
                removed.removeAll(after);
                changes.add("permissions +" + added + " -" + removed);
                role.getPermissions().clear();
                role.getPermissions().addAll(next);
            }
        }

        if (!changes.isEmpty()) {
            role.setUpdatedAt(LocalDateTime.now(clock));
            role = roleRepository.saveAndFlush(role);
            audit.record("ROLE_UPDATE", IamAuditService.TARGET_ROLE, roleId, String.join("; ", changes));
            authorityService.evictAll();
        }
        return toResponse(role);
    }

    @Transactional
    public void delete(int roleId) {
        IamRole role = load(roleId);
        if (role.isSystem()) throw new AppException(ErrorCode.ROLE_SYSTEM_PROTECTED);
        guard.requireCovers(role);
        if (userRoleRepository.countByIdRoleId(roleId) > 0) throw new AppException(ErrorCode.ROLE_IN_USE);
        roleRepository.delete(role);
        audit.record("ROLE_DELETE", IamAuditService.TARGET_ROLE, roleId,
                "code=" + role.getCode() + "; permissions=" + codesOf(role.getPermissions()));
        authorityService.evictAll();
    }

    // ---------------------------------------------------------------------------------------------

    private IamRole load(int roleId) {
        return roleRepository.findWithPermissionsByRoleId(roleId)
                .orElseThrow(() -> new AppException(ErrorCode.ROLE_NOT_FOUND));
    }

    private Set<IamPermission> resolvePermissions(List<String> codes) {
        if (codes == null || codes.isEmpty()) return new LinkedHashSet<>();
        Set<String> wanted = new TreeSet<>(codes);
        Map<String, IamPermission> found = permissionRepository.findAllById(wanted).stream()
                .filter(IamPermission::isActive)
                .collect(Collectors.toMap(IamPermission::getCode, Function.identity()));
        if (found.size() != wanted.size()) throw new AppException(ErrorCode.PERMISSION_NOT_FOUND);
        return wanted.stream().map(found::get).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Set<String> codesOf(Set<IamPermission> permissions) {
        return permissions.stream().map(IamPermission::getCode).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase();
        if (!ROLE_CODE.matcher(code).matches()) throw new AppException(ErrorCode.ROLE_CODE_INVALID);
        return code;
    }

    private static String requireName(String raw) {
        if (!StringUtils.hasText(raw)) throw new AppException(ErrorCode.ROLE_NAME_REQUIRED);
        return raw.trim();
    }

    private static String trimToNull(String raw) {
        return StringUtils.hasText(raw) ? raw.trim() : null;
    }

    private RoleResponse toResponse(IamRole role) {
        List<String> permissions = role.isSuperAdmin()
                ? List.of("*")
                : List.copyOf(codesOf(role.getPermissions()));
        return new RoleResponse(role.getRoleId(), role.getCode(), role.getName(), role.getDescription(),
                role.isSystem(), role.isSuperAdmin(), permissions,
                role.getRoleId() == null ? 0 : userRoleRepository.countByIdRoleId(role.getRoleId()),
                role.getUpdatedAt(), role.getVersion());
    }
}
