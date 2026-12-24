package com.n3.mebe.shared.security;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hàm kiểm tra quyền dùng chung trong SpEL ({@code @access...}).
 *
 * <ul>
 *   <li>{@code @access.can('order:read', 'order', #id)}: có {@code order:read:all}, hoặc có
 *       {@code order:read:own} và là chủ đơn. Chủ sở hữu tra qua {@link OwnershipResolver}.</li>
 *   <li>{@code @access.isSelfOr(#userId, 'user:read:all')}: chính mình, hoặc có quyền.</li>
 * </ul>
 */
@Component("access")
public class AccessGuard {

    private final Map<String, OwnershipResolver> resolvers = new HashMap<>();

    public AccessGuard(List<OwnershipResolver> resolvers) {
        for (OwnershipResolver r : resolvers) {
            if (this.resolvers.put(r.resourceType(), r) != null) {
                throw new IllegalStateException("Trùng OwnershipResolver cho loại tài nguyên '" + r.resourceType() + "'");
            }
        }
    }

    /** {@code base:all}, hoặc {@code base:own} + là chủ sở hữu tài nguyên. */
    public boolean can(String base, String resourceType, Object resourceId) {
        if (CurrentUser.hasAuthority(base + ":all")) return true;
        if (!CurrentUser.hasAuthority(base + ":own")) return false;
        OwnershipResolver resolver = resolvers.get(resourceType);
        if (resolver == null) {
            throw new IllegalStateException("Chưa có OwnershipResolver cho loại tài nguyên '" + resourceType + "'");
        }
        return resolver.ownerOf(resourceId).map(this::isSelf).orElse(false);
    }

    public boolean isSelf(Integer userId) {
        return userId != null && CurrentUser.id().map(userId::equals).orElse(false);
    }

    public boolean isSelfOr(Integer userId, String permission) {
        return isSelf(userId) || CurrentUser.hasAuthority(permission);
    }

    public boolean isSelfUsernameOr(String username, String permission) {
        boolean self = username != null
                && CurrentUser.get().map(u -> username.equalsIgnoreCase(u.username())).orElse(false);
        return self || CurrentUser.hasAuthority(permission);
    }
}
