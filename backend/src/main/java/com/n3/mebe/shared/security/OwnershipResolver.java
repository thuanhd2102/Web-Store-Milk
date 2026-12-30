package com.n3.mebe.shared.security;

import java.util.Optional;

/**
 * Cho biết chủ sở hữu (userId) của một loại tài nguyên. Mỗi module có tài nguyên "của riêng user"
 * khai báo 1 bean; sau đó mọi endpoint dùng chung:
 * {@code @PreAuthorize("@access.can('order:read', 'order', #id)")}.
 * Thêm loại tài nguyên mới = thêm 1 bean, không sửa AccessGuard hay security config.
 */
public interface OwnershipResolver {

    /** Tên loại tài nguyên dùng trong SpEL, vd {@code order}, {@code review}, {@code address}. */
    String resourceType();

    /** userId chủ sở hữu; empty nếu tài nguyên không tồn tại hoặc không thuộc về ai (vd đơn của khách vãng lai). */
    Optional<Integer> ownerOf(Object resourceId);
}
