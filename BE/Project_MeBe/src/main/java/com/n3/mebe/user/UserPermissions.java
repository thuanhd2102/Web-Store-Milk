package com.n3.mebe.user;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module user. Thêm quyền mới: thêm hằng số + 1 dòng trong {@link #permissions()}. */
@Component
public class UserPermissions implements PermissionProvider {

    public static final String USER_READ_ALL = "user:read:all";
    public static final String USER_CREATE = "user:create";
    public static final String USER_UPDATE_ALL = "user:update:all";
    public static final String USER_BAN = "user:ban";
    public static final String USER_DELETE = "user:delete";
    public static final String USER_ROLE_ASSIGN = "user:role:assign";
    public static final String ADDRESS_MANAGE_OWN = "address:manage:own";
    public static final String ADDRESS_MANAGE_ALL = "address:manage:all";

    @Override
    public String module() {
        return "user";
    }

    @Override
    public String moduleName() {
        return "Người dùng";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
            PermissionDefinition.of(USER_READ_ALL, "Xem mọi người dùng", "Xem danh sách, tìm kiếm, xem chi tiết người dùng khác"),
            PermissionDefinition.of(USER_CREATE, "Tạo người dùng", "Tạo tài khoản từ trang quản trị"),
            PermissionDefinition.of(USER_UPDATE_ALL, "Sửa người dùng khác", "Sửa thông tin tài khoản của người khác"),
            PermissionDefinition.of(USER_BAN, "Khoá/mở khoá tài khoản", "Đổi trạng thái hoạt động của tài khoản"),
            PermissionDefinition.of(USER_DELETE, "Xoá người dùng", "Xoá tài khoản"),
            PermissionDefinition.of(USER_ROLE_ASSIGN, "Đổi vai trò (API cũ)", "Đổi vai trò qua API /user/update_role (sẽ thay bằng API IAM)"),
            PermissionDefinition.of(ADDRESS_MANAGE_OWN, "Quản lý địa chỉ của mình", "Thêm, sửa, xoá địa chỉ giao hàng của chính mình"),
            PermissionDefinition.of(ADDRESS_MANAGE_ALL, "Quản lý địa chỉ của mọi người", "Thêm, sửa, xoá địa chỉ giao hàng của bất kỳ ai")
        );
    }
}
