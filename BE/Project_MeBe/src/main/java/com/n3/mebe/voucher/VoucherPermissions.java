package com.n3.mebe.voucher;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module voucher. Thêm quyền mới: thêm hằng số + 1 dòng trong {@link #permissions()}. */
@Component
public class VoucherPermissions implements PermissionProvider {

    public static final String VOUCHER_MANAGE = "voucher:manage";

    @Override
    public String module() {
        return "voucher";
    }

    @Override
    public String moduleName() {
        return "Khuyến mãi";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
            PermissionDefinition.of(VOUCHER_MANAGE, "Quản lý voucher", "Tạo, sửa, bật/tắt, xoá voucher")
        );
    }
}
