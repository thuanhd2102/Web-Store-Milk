package com.n3.mebe.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code version} bắt buộc khi sửa. {@code branchId} null: kho tổng. */
public record WarehouseRequest(
        @NotBlank(message = "Vui lòng nhập mã kho")
        @Pattern(regexp = "[A-Z0-9_-]{2,30}", message = "Mã gồm 2-30 chữ in hoa không dấu, số, gạch ngang hoặc gạch dưới")
        String code,
        @NotBlank(message = "Vui lòng nhập tên kho")
        @Size(max = 100, message = "Tên tối đa 100 ký tự")
        String name,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
        String address,
        Integer branchId,
        @NotNull(message = "Vui lòng chọn trạng thái")
        Boolean active,
        Long version) {
}
