package com.n3.mebe.order.dto.response;

import java.math.BigDecimal;

import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.catalog.dto.response.ProductSummaryResponse;
import lombok.Data;

@Data
public class OrderDetailsResponse {

    private int odId;

    private OrderResponse order;
    /** Tên, ảnh là của lúc mua; các trường còn lại là của sản phẩm hiện tại. */
    private ProductSummaryResponse product;
    private int quantity;
    private BigDecimal price;
    private BigDecimal salePrice;
}
