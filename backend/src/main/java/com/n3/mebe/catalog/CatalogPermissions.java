package com.n3.mebe.catalog;

import com.n3.mebe.shared.security.PermissionDefinition;
import com.n3.mebe.shared.security.PermissionProvider;
import org.springframework.stereotype.Component;

import java.util.List;

/** Quyền của module catalog. Thêm quyền mới: thêm hằng số + 1 dòng trong {@link #permissions()}. */
@Component
public class CatalogPermissions implements PermissionProvider {

    public static final String CATEGORY_MANAGE = "category:manage";
    public static final String PRODUCT_CREATE = "product:create";
    public static final String PRODUCT_UPDATE = "product:update";
    public static final String PRODUCT_DELETE = "product:delete";
    public static final String REVIEW_CREATE = "review:create";
    public static final String REVIEW_MANAGE_OWN = "review:manage:own";
    public static final String REVIEW_MANAGE_ALL = "review:manage:all";

    @Override
    public String module() {
        return "catalog";
    }

    @Override
    public String moduleName() {
        return "Sản phẩm & danh mục";
    }

    @Override
    public List<PermissionDefinition> permissions() {
        return List.of(
            PermissionDefinition.of(CATEGORY_MANAGE, "Quản lý danh mục", "Tạo, sửa, xoá danh mục và danh mục con"),
            PermissionDefinition.of(PRODUCT_CREATE, "Tạo sản phẩm", "Thêm sản phẩm mới"),
            PermissionDefinition.of(PRODUCT_UPDATE, "Sửa sản phẩm", "Sửa thông tin, giá, trạng thái sản phẩm"),
            PermissionDefinition.of(PRODUCT_DELETE, "Xoá sản phẩm", "Ngừng bán hoặc xoá hẳn sản phẩm"),
            PermissionDefinition.of(REVIEW_CREATE, "Viết đánh giá", "Viết đánh giá sản phẩm"),
            PermissionDefinition.of(REVIEW_MANAGE_OWN, "Sửa/xoá đánh giá của mình", "Sửa, xoá đánh giá do chính mình viết"),
            PermissionDefinition.of(REVIEW_MANAGE_ALL, "Kiểm duyệt đánh giá", "Sửa, xoá đánh giá của bất kỳ ai")
        );
    }
}
