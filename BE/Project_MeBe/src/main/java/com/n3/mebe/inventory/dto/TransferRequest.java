package com.n3.mebe.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TransferRequest(
        @NotNull(message = "Vui lòng chọn kho đi") Integer fromWarehouseId,
        @NotNull(message = "Vui lòng chọn kho đến") Integer toWarehouseId,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự") String note,
        @NotEmpty(message = "Vui lòng chọn sản phẩm")
        @Size(max = 200, message = "Mỗi phiếu tối đa 200 sản phẩm")
        List<@Valid @NotNull Line> lines) {

    public record Line(
            @NotNull(message = "Vui lòng chọn sản phẩm") Integer productId,
            @NotNull(message = "Vui lòng nhập số lượng")
            @Min(value = 1, message = "Số lượng phải từ 1")
            @Max(value = 1_000_000, message = "Số lượng tối đa 1.000.000")
            Integer quantity) {
    }
}
