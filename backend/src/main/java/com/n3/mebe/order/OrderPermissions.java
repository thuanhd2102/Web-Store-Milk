package com.n3.mebe.order;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module order. Thêm quyền mới: thêm hằng số + 1 dòng trong {@link #permissions()}. */
@Component
public class OrderPermissions implements PermissionProvider {

    public static final String ORDER_READ_OWN = "order:read:own";
    public static final String ORDER_READ_ALL = "order:read:all";
    public static final String ORDER_CANCEL_OWN = "order:cancel:own";
    public static final String ORDER_CANCEL_ALL = "order:cancel:all";
    public static final String ORDER_UPDATE = "order:update";
    public static final String ORDER_REFUND = "order:refund";

    @Override
    public String module() {
        return "order";
    }

    @Override
    public String moduleName() {
        return "Đơn hàng";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
            PermissionDefinition.of(ORDER_READ_OWN, "Xem đơn của mình", "Xem đơn hàng và chi tiết đơn do chính mình đặt"),
            PermissionDefinition.of(ORDER_READ_ALL, "Xem mọi đơn hàng", "Xem, tìm kiếm tất cả đơn hàng"),
            PermissionDefinition.of(ORDER_CANCEL_OWN, "Huỷ đơn của mình", "Huỷ đơn hàng do chính mình đặt"),
            PermissionDefinition.of(ORDER_CANCEL_ALL, "Huỷ mọi đơn hàng", "Huỷ đơn hàng của bất kỳ ai"),
            PermissionDefinition.of(ORDER_UPDATE, "Cập nhật đơn hàng", "Đổi trạng thái, sửa thông tin đơn hàng"),
            PermissionDefinition.of(ORDER_REFUND, "Hoàn tiền", "Tạo đơn hoàn tiền")
        );
    }
}
