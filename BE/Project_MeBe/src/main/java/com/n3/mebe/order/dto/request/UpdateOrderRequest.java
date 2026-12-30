package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Phần của đơn được sửa sau khi đặt. Tiền do server tính lúc đặt, trạng thái đổi qua /order/status. */
@Data
public class UpdateOrderRequest {

    @NotBlank(message = "INVALID_SHIP_ADDRESS")
    @Size(max = 255, message = "Địa chỉ giao hàng tối đa 255 ký tự")
    private String shipAddress;
    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;
}
