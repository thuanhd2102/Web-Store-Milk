package com.n3.mebe.iam.dto;

import java.util.List;

/** Cho FE ẩn/hiện menu, nút theo quyền. FE chỉ ẩn cho dễ dùng, BE vẫn luôn kiểm tra. */
public record MyPermissionsResponse(int userId, String username, boolean superAdmin, List<String> roles,
                                    List<String> permissions) {
}
