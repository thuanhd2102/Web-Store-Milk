package com.n3.mebe.iam.service;

import com.n3.mebe.iam.entity.IamPermission;
import com.n3.mebe.iam.entity.IamRole;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.CurrentUser;
import org.springframework.stereotype.Component;

import java.util.Collection;

/**
 * Chống leo thang đặc quyền: người thao tác chỉ được cấp/gỡ/sửa những quyền mà chính mình có.
 * Vd. người có iam:role:manage nhưng không có voucher:manage thì không tạo được role có voucher:manage,
 * và không gán được role SUPER_ADMIN nếu chính mình không phải super admin.
 */
@Component
public class PrivilegeGuard {

    public boolean actorIsSuperAdmin() {
        return CurrentUser.hasAuthority(IamAuthorityService.SUPER_ADMIN_AUTHORITY);
    }

    /** Người thao tác phải "phủ" được role: có mọi quyền của role (role super admin thì phải là super admin). */
    public void requireCovers(IamRole role) {
        if (!covers(role)) throw new AppException(ErrorCode.PERMISSION_ESCALATION);
    }

    public boolean covers(IamRole role) {
        if (actorIsSuperAdmin()) return true;
        return !role.isSuperAdmin()
                && role.getPermissions().stream().map(IamPermission::getCode).allMatch(CurrentUser::hasAuthority);
    }

    public void requireCoversCodes(Collection<String> codes) {
        if (actorIsSuperAdmin()) return;
        for (String code : codes) {
            if (!CurrentUser.hasAuthority(code)) throw new AppException(ErrorCode.PERMISSION_ESCALATION);
        }
    }
}
