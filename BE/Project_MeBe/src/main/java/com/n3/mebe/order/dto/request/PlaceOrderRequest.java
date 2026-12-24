package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;

/**
 * Request đặt hàng (COD và VNPay).
 * Không có totalAmount, price, status, paymentStatus, orderType: server tự tính và tự đặt.
 * FE cũ vẫn gửi các field đó, Jackson bỏ qua field lạ nên không cần sửa FE ngay.
 */
@Data
public class PlaceOrderRequest {

    // Khách vãng lai: thông tin người nhận. null nếu là member.
    @Valid
    private OrderUserCreateRequest guest;

    // Member: id người dùng (Giai đoạn A4 sẽ lấy từ JWT thay vì request)
    private int userId;

    // 0 = không dùng voucher
    private int voucherId;

    @NotBlank(message = "INVALID_SHIP_ADDRESS")
    @Size(max = 255, message = "Địa chỉ giao hàng tối đa 255 ký tự")
    private String shipAddress;

    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;

    @NotEmpty(message = "INVALID_ORDER_ITEM")
    @Valid
    private List<OrderItemRequest> item;
}
