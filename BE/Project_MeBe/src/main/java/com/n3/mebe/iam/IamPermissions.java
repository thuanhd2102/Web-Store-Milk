package com.n3.mebe.iam;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module iam. Thêm quyền mới: thêm hằng số + 1 dòng trong {@link #permissions()}. */
@Component
public class IamPermissions implements PermissionProvider {

    public static final String ROLE_READ = "iam:role:read";
    public static final String ROLE_MANAGE = "iam:role:manage";
    public static final String USER_ROLE_ASSIGN = "iam:user-role:assign";
    public static final String AUDIT_READ = "iam:audit:read";

    @Override
    public String module() {
        return "iam";
    }

    @Override
    public String moduleName() {
        return "Phân quyền";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
            PermissionDefinition.of(ROLE_READ, "Xem vai trò và quyền", "Xem danh sách vai trò, quyền, vai trò của người dùng"),
            PermissionDefinition.of(ROLE_MANAGE, "Quản lý vai trò", "Tạo, sửa, xoá vai trò và chọn quyền cho vai trò"),
            PermissionDefinition.of(USER_ROLE_ASSIGN, "Gán vai trò", "Gán, gỡ vai trò của người dùng"),
            PermissionDefinition.of(AUDIT_READ, "Xem nhật ký phân quyền", "Xem lịch sử thay đổi vai trò và quyền")
        );
    }
}
