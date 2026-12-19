package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Một dòng hàng khi đặt hàng. Chỉ nhận productId và số lượng:
 * giá luôn lấy từ DB, mọi field giá client gửi lên (price, salePrice...) bị bỏ qua.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemRequest {

    @Min(value = 1, message = "INVALID_ORDER_ITEM")
    private int productId;

    @Min(value = 1, message = "INVALID_ORDER_ITEM")
    private int quantity;
}
