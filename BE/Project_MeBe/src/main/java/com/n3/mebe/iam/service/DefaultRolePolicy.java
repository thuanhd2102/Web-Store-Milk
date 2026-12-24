package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.user.entity.UserRole;

import java.util.Optional;

/**
 * Role mặc định theo giá trị cũ [user].[role]. Dùng khi user mới được tạo (đăng ký, admin tạo)
 * và khi API cũ /user/update_role đổi role. Muốn đổi role mặc định chỉ sửa ở đây.
 */
public final class DefaultRolePolicy {

    private DefaultRolePolicy() {
    }

    public static Optional<String> roleCodeFor(UserRole legacyRole) {
        if (legacyRole == null) return Optional.empty();
        return Optional.of(switch (legacyRole) {
            case ADMIN -> IamRole.SUPER_ADMIN;
            case STAFF -> IamRole.STAFF;
            case MEMBER -> IamRole.MEMBER;
            case GUEST -> IamRole.GUEST;
        });
    }
}
