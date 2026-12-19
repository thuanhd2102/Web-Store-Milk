package com.n3.mebe.iam.dto;

import java.util.List;

/**
 * Tạo/sửa role. Sửa role hệ thống thì {@code code} bị bỏ qua (không đổi được).
 * {@code version} (khi sửa) để chống ghi đè lẫn nhau: lệch version → 409.
 */
public record RoleRequest(String code, String name, String description, List<String> permissions, Long version) {
}
