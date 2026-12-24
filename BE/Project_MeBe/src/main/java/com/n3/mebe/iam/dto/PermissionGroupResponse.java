package com.n3.mebe.iam.dto;

import java.util.List;

/** Nhóm quyền theo module, cho màn hình tick chọn quyền. */
public record PermissionGroupResponse(String module, String moduleName, List<Item> permissions) {

    public record Item(String code, String name, String description, String scope) {
    }
}
