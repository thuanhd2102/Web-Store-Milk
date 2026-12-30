package com.n3.mebe.iam.service;

import com.n3.mebe.iam.dto.UserRolesResponse;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamRoleRepository;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.CurrentUser;
import com.n3.mebe.user.entity.UserRole;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Gán role cho user. Luôn giữ ít nhất 1 super admin đang hoạt động, và chặn leo thang đặc quyền. */
@Service
@RequiredArgsConstructor
public class UserRoleService {

    private final IIamUserRoleRepository userRoleRepository;
    private final IIamRoleRepository roleRepository;
    private final IUserRepository userRepository;
    private final PrivilegeGuard guard;
    private final IamAuditService audit;
    private final IamAuthorityService authorityService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public UserRolesResponse getRoles(int userId) {
        requireUser(userId);
        return toResponse(userId, userRoleRepository.findByUserId(userId).stream().map(IamUserRole::getRole).toList());
    }

    /** Role của nhiều user một lượt (cho trang danh sách). User không có role thì trả danh sách rỗng. */
    @Transactional(readOnly = true)
    public List<UserRolesResponse> getRolesOf(Collection<Integer> userIds) {
        Set<Integer> ids = new TreeSet<>(userIds);
        if (ids.isEmpty()) return List.of();
        Map<Integer, List<IamRole>> byUser = userRoleRepository.findByUserIds(ids).stream()
                .collect(Collectors.groupingBy(l -> l.getId().getUserId(),
                        Collectors.mapping(IamUserRole::getRole, Collectors.toList())));
        return ids.stream().map(id -> toResponse(id, byUser.getOrDefault(id, List.of()))).toList();
    }

    /**
     * Gọi khi user bị khoá/mở khoá/xoá: chỉ super admin mới được đụng tới super admin,
     * và luôn phải còn ít nhất một super admin khác đang hoạt động.
     */
    @Transactional(readOnly = true)
    public void requireCanDisable(int userId) {
        if (userRoleRepository.findByUserId(userId).stream().noneMatch(l -> l.getRole().isSuperAdmin())) return;
        if (!guard.actorIsSuperAdmin()) throw new AppException(ErrorCode.PERMISSION_ESCALATION);
        if (userRoleRepository.countActiveSuperAdminsExcept(userId, UserStatus.BANNED) == 0) {
            throw new AppException(ErrorCode.LAST_SUPER_ADMIN);
        }
    }

    /**
     * Đổi email/mật khẩu của người khác là đăng nhập được thành họ, nên người thao tác phải có mọi quyền
     * của họ. Role khách hàng (MEMBER) được bỏ qua để nhân viên vẫn hỗ trợ được khách.
     */
    @Transactional(readOnly = true)
    public void requireCanChangeCredentials(int userId) {
        if (CurrentUser.id().filter(id -> id == userId).isPresent()) return;
        for (IamUserRole link : userRoleRepository.findByUserId(userId)) {
            if (IamRole.MEMBER.equals(link.getRole().getCode())) continue;
            if (!guard.covers(withPermissions(link.getRole()))) throw new AppException(ErrorCode.TARGET_HAS_MORE_ACCESS);
        }
    }

    /** API quản trị: thay toàn bộ role của user. */
    @Transactional
    public UserRolesResponse setRoles(int userId, Collection<Integer> roleIds) {
        requireUser(userId);
        Set<Integer> wantedIds = roleIds == null ? Set.of() : new TreeSet<>(roleIds);
        List<IamRole> wanted = roleRepository.findAllWithPermissionsByRoleIdIn(wantedIds);
        if (wanted.size() != wantedIds.size()) throw new AppException(ErrorCode.ROLE_NOT_FOUND);

        List<IamUserRole> current = userRoleRepository.findByUserId(userId);
        Map<Integer, IamRole> currentRoles = current.stream()
                .collect(Collectors.toMap(l -> l.getRole().getRoleId(), IamUserRole::getRole));
        // Chỉ cần "phủ" các role thay đổi; role giữ nguyên thì không kiểm tra.
        for (IamRole role : wanted) {
            if (!currentRoles.containsKey(role.getRoleId())) guard.requireCovers(withPermissions(role));
        }
        for (IamRole role : currentRoles.values()) {
            if (!wantedIds.contains(role.getRoleId())) guard.requireCovers(withPermissions(role));
        }
        replace(userId, current, wanted, "USER_ROLES_SET");
        return toResponse(userId, wanted);
    }

    /** User mới tạo (đăng ký, admin tạo...): gán role mặc định nếu chưa có role nào. */
    @Transactional
    public void assignDefaultIfMissing(int userId, UserRole legacyRole) {
        if (userRoleRepository.existsByIdUserId(userId)) return;
        DefaultRolePolicy.roleCodeFor(legacyRole).flatMap(roleRepository::findByCode).ifPresent(role -> {
            userRoleRepository.save(IamUserRole.of(userId, role, CurrentUser.id().orElse(null), LocalDateTime.now(clock)));
            audit.record("USER_ROLE_DEFAULT", IamAuditService.TARGET_USER, userId, "roles=[" + role.getCode() + "]");
            authorityService.evictUser(userId);
        });
    }

    /** API cũ /user/update_role đổi cột [user].[role]: thay role của user bằng role tương ứng. */
    @Transactional
    public void syncFromLegacy(int userId, UserRole legacyRole) {
        IamRole target = DefaultRolePolicy.roleCodeFor(legacyRole).flatMap(roleRepository::findByCode).orElse(null);
        if (target == null) return;
        List<IamUserRole> current = userRoleRepository.findByUserId(userId);
        if (CurrentUser.get().isPresent()) {
            guard.requireCovers(withPermissions(target));
            for (IamUserRole link : current) guard.requireCovers(withPermissions(link.getRole()));
        }
        replace(userId, current, List.of(target), "USER_ROLE_LEGACY_SYNC");
    }

    // ---------------------------------------------------------------------------------------------

    private void replace(int userId, List<IamUserRole> current, List<IamRole> next, String action) {
        boolean hadSuper = current.stream().anyMatch(l -> l.getRole().isSuperAdmin());
        boolean hasSuper = next.stream().anyMatch(IamRole::isSuperAdmin);
        if (hadSuper && !hasSuper
                && userRoleRepository.countActiveSuperAdminsExcept(userId, UserStatus.BANNED) == 0) {
            throw new AppException(ErrorCode.LAST_SUPER_ADMIN);
        }

        Set<String> before = current.stream().map(l -> l.getRole().getCode()).collect(Collectors.toCollection(TreeSet::new));
        Set<String> after = next.stream().map(IamRole::getCode).collect(Collectors.toCollection(TreeSet::new));
        if (before.equals(after)) return;

        userRoleRepository.deleteAll(current);
        userRoleRepository.flush();
        Integer actor = CurrentUser.id().orElse(null);
        LocalDateTime now = LocalDateTime.now(clock);
        userRoleRepository.saveAll(next.stream().map(r -> IamUserRole.of(userId, r, actor, now)).toList());

        audit.record(action, IamAuditService.TARGET_USER, userId, "roles: " + before + " -> " + after);
        authorityService.evictUser(userId);
    }

    /** Role lấy qua quan hệ có thể chưa nạp permissions; nạp lại để kiểm tra leo thang. */
    private IamRole withPermissions(IamRole role) {
        return roleRepository.findWithPermissionsByRoleId(role.getRoleId()).orElse(role);
    }

    private void requireUser(int userId) {
        if (!userRepository.existsById(userId)) throw new AppException(ErrorCode.NO_USER_EXIST);
    }

    private static UserRolesResponse toResponse(int userId, List<IamRole> roles) {
        return new UserRolesResponse(userId, roles.stream()
                .sorted(Comparator.comparing(IamRole::getRoleId))
                .map(r -> new UserRolesResponse.RoleSummary(r.getRoleId(), r.getCode(), r.getName()))
                .toList());
    }
}
