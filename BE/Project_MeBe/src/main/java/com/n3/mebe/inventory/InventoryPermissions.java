package com.n3.mebe.inventory;

import com.n3.mebe.branch.service.BranchScope;
import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Quyền của module inventory. Người không có {@code inventory:scope:all} chỉ làm việc với kho của
 * cửa hàng mình được gán ({@link BranchScope}).
 */
@Component
public class InventoryPermissions implements PermissionProvider {

    public static final String READ = "inventory:read";
    public static final String ADJUST = "inventory:adjust";
    public static final String TRANSFER = "inventory:transfer";
    public static final String WAREHOUSE_MANAGE = "inventory:warehouse:manage";

    @Override
    public String module() {
        return "inventory";
    }

    @Override
    public String moduleName() {
        return "Kho hàng";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
                PermissionDefinition.of(READ, "Xem tồn kho", "Xem tồn, lịch sử nhập xuất và phiếu chuyển kho"),
                PermissionDefinition.of(ADJUST, "Nhập, xuất huỷ, kiểm kê", "Thay đổi số lượng tồn, đặt mức tồn tối thiểu"),
                PermissionDefinition.of(TRANSFER, "Chuyển kho", "Tạo phiếu chuyển, xuất hàng và nhận hàng"),
                PermissionDefinition.of(BranchScope.ALL, "Làm việc với mọi kho",
                        "Không có quyền này thì chỉ thấy kho của cửa hàng được gán"),
                PermissionDefinition.of(WAREHOUSE_MANAGE, "Quản lý danh sách kho",
                        "Thêm, sửa kho và chọn kho cấp hàng cho website"));
    }
}
