package com.n3.mebe.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Phiếu nhập, xuất huỷ hoặc kiểm kê cho một kho.
 */
public record StockAdjustmentRequest(
        @NotNull(message = "Vui lòng chọn kho") Integer warehouseId,
        @NotNull(message = "Vui lòng chọn loại phiếu") Type type,
        @NotBlank(message = "Vui lòng nhập lý do")
        @Size(max = 255, message = "Lý do tối đa 255 ký tự")
        String reason,
        @NotEmpty(message = "Vui lòng chọn sản phẩm")
        @Size(max = 200, message = "Mỗi phiếu tối đa 200 sản phẩm")
        List<@Valid @NotNull Line> lines) {

    public enum Type { RECEIPT, DISPOSAL, COUNT }

    /**
     * @param quantity RECEIPT, DISPOSAL: số nhập/xuất. COUNT: số đếm được.
     * @param expected chỉ COUNT: tồn hệ thống lúc bắt đầu đếm. Chênh lệch = quantity - expected, nên hàng bán
     *                 ra trong lúc đếm không bị tính thành chênh lệch.
     */
    public record Line(
            @NotNull(message = "Vui lòng chọn sản phẩm") Integer productId,
            @NotNull(message = "Vui lòng nhập số lượng")
            @Min(value = 0, message = "Số lượng không thể âm")
            @Max(value = 1_000_000, message = "Số lượng tối đa 1.000.000")
            Integer quantity,
            @Min(value = 0, message = "Số lượng không thể âm") Integer expected) {
    }
}
