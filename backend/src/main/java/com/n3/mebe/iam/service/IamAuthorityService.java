package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamUserRole;
import com.n3.mebe.iam.repository.IIamUserRoleRepository;
import com.n3.mebe.shared.security.AuthorityResolver;
import com.n3.mebe.shared.security.ResolvedAccess;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.user.repository.IUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tra quyền hiệu lực của user: role (bảng iam_user_role) → permission, cộng {@code ROLE_<code>}.
 * Kết quả được cache (Redis) theo userId; mọi thay đổi role/quyền/trạng thái user đều xoá cache
 * nên có hiệu lực ngay ở request kế tiếp, không cần đăng nhập lại.
 */
@Service
@RequiredArgsConstructor
public class IamAuthorityService implements AuthorityResolver {

    public static final String CACHE = "iam-access";
    /** Authority thêm cho user có role super admin, dùng trong SpEL: {@code hasRole('SUPER_ADMIN')}. */
    public static final String SUPER_ADMIN_AUTHORITY = "ROLE_SUPER_ADMIN";

    private final IUserRepository userRepository;
    private final IIamUserRoleRepository userRoleRepository;
    private final PermissionCatalog catalog;
    private final CacheManager cacheManager;

    @Override
    @Cacheable(cacheNames = CACHE, key = "#userId")
    @Transactional(readOnly = true)
    public ResolvedAccess resolve(int userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getStatus() == UserStatus.BANNED) {
            return ResolvedAccess.inactive();
        }

        List<IamUserRole> links = userRoleRepository.findByUserId(userId);
        Set<String> authorities = new TreeSet<>();
        boolean superAdmin = false;
        for (IamUserRole link : links) {
            authorities.add("ROLE_" + link.getRole().getCode());
            superAdmin |= link.getRole().isSuperAdmin();
        }
        if (superAdmin) {
            authorities.add(SUPER_ADMIN_AUTHORITY);
            authorities.addAll(catalog.codes());
        } else if (!links.isEmpty()) {
            authorities.addAll(userRoleRepository.findPermissionCodesByUserId(userId));
        }
        return new ResolvedAccess(true, user.getUsername(), authorities);
    }

    public void evictUser(int userId) {
        runNowAndAfterCommit(() -> cache().evict(userId));
    }

    public void evictAll() {
        runNowAndAfterCommit(() -> cache().clear());
    }

    private Cache cache() {
        Cache cache = cacheManager.getCache(CACHE);
        return cache != null ? cache : new org.springframework.cache.support.NoOpCache(CACHE);
    }

    /** Xoá ngay, và xoá lần nữa sau commit để request đọc dữ liệu cũ giữa chừng không ghi lại cache cũ. */
    private static void runNowAndAfterCommit(Runnable action) {
        action.run();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        }
    }
}
