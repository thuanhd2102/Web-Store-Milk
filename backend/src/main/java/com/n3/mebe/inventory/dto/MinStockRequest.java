package com.n3.mebe.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MinStockRequest(
        @NotNull(message = "Vui lòng chọn kho") Integer warehouseId,
        @NotNull(message = "Vui lòng chọn sản phẩm") Integer productId,
        @NotNull(message = "Vui lòng nhập mức tối thiểu")
        @Min(value = 0, message = "Mức tối thiểu không thể âm")
        @Max(value = 1_000_000, message = "Mức tối thiểu tối đa 1.000.000")
        Integer minStock) {
}
