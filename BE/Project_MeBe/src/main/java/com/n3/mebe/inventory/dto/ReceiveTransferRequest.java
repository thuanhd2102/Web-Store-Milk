package com.n3.mebe.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Số thực nhận từng sản phẩm; phải đủ mọi dòng của phiếu. Nhận thiếu thì {@code note} bắt buộc. */
public record ReceiveTransferRequest(
        @NotEmpty(message = "Vui lòng nhập số thực nhận") List<@Valid @NotNull Line> lines,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự") String note) {

    public record Line(
            @NotNull(message = "Vui lòng chọn sản phẩm") Integer productId,
            @NotNull(message = "Vui lòng nhập số thực nhận")
            @Min(value = 0, message = "Số lượng không thể âm")
            Integer quantity) {
    }
}
