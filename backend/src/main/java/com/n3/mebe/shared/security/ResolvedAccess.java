package com.n3.mebe.shared.security;

import java.io.Serializable;
import java.util.Set;
import java.util.TreeSet;

/**
 * Kết quả tra quyền của một user. {@code active = false} khi user không tồn tại hoặc bị khoá:
 * khi đó request coi như chưa đăng nhập dù token còn hạn.
 */
public record ResolvedAccess(boolean active, String username, Set<String> authorities) implements Serializable {

    public ResolvedAccess {
        authorities = authorities == null ? new TreeSet<>() : new TreeSet<>(authorities);
    }

    public static ResolvedAccess inactive() {
        return new ResolvedAccess(false, null, Set.of());
    }
}
