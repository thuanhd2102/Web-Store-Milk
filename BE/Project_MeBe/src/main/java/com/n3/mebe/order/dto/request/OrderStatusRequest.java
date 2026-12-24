package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.order.entity.OrderStatus;


import lombok.Data;

@Data
public class OrderStatusRequest {
    @Min(value = 1, message = "ORDER_NO_EXIST")
    private int orderId;
    @NotNull(message = "Vui lòng chọn trạng thái đơn hàng")
    private OrderStatus status;
}
