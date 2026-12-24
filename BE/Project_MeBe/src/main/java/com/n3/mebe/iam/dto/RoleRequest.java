package com.n3.mebe.iam.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Tạo/sửa role. Sửa role hệ thống thì {@code code} bị bỏ qua (không đổi được).
 * {@code version} (khi sửa) để chống ghi đè lẫn nhau: lệch version → 409.
 */
public record RoleRequest(
        String code,
        @Size(max = 100, message = "Tên vai trò tối đa 100 ký tự") String name,
        @Size(max = 255, message = "Mô tả tối đa 255 ký tự") String description,
        List<String> permissions, Long version) {
}
