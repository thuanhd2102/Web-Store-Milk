package com.n3.mebe.shared.security;

/**
 * Tra quyền hiệu lực (permission + {@code ROLE_<code>}) của user. Module {@code iam} cài đặt,
 * phần xác thực JWT chỉ biết interface này.
 */
public interface AuthorityResolver {

    ResolvedAccess resolve(int userId);
}
