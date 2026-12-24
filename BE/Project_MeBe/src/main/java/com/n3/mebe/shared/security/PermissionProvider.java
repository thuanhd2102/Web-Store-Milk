package com.n3.mebe.shared.security;

import java.util.List;

/**
 * Mỗi module khai báo danh sách quyền của mình bằng một bean implement interface này.
 * Module {@code iam} gom tất cả lại và đồng bộ vào DB lúc khởi động, nên thêm quyền mới
 * chỉ cần thêm 1 dòng ở đây; giao diện quản trị tự hiện quyền mới để admin tick chọn.
 * Module khai báo quyền KHÔNG phụ thuộc vào {@code iam}.
 */
public interface PermissionProvider {

    /** Mã module, vd {@code catalog}. */
    String module();

    /** Tên nhóm hiển thị trên giao diện, vd "Sản phẩm & danh mục". */
    String moduleName();

    List<PermissionDefinition> permissions();
}
