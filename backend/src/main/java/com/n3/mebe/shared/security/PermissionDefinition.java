package com.n3.mebe.shared.security;

/**
 * Một quyền do code khai báo. Trang quản trị dùng các trường này để tự dựng màn hình tick chọn.
 *
 * @param code        mã quyền dùng trong {@code @PreAuthorize("hasAuthority('product:create')")}
 * @param name        tên hiển thị ngắn ("Tạo sản phẩm")
 * @param description mô tả cho admin
 * @param scope       phạm vi dữ liệu nếu có: {@code own}, {@code all}; null nếu không áp dụng
 */
public record PermissionDefinition(String code, String name, String description, String scope) {

    public static PermissionDefinition of(String code, String name, String description) {
        return new PermissionDefinition(code, name, description, scopeOf(code));
    }

    /** Lấy phạm vi từ đuôi mã: {@code order:read:own} → {@code own}. */
    static String scopeOf(String code) {
        if (code.endsWith(":own")) return "own";
        if (code.endsWith(":all")) return "all";
        return null;
    }
}
