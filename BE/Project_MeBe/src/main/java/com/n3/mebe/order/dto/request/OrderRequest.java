package com.n3.mebe.order.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;
import com.n3.mebe.order.entity.OrderStatus;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;


import com.n3.mebe.order.dto.request.OrderDetailsRequest;
import lombok.Data;

import java.util.List;

@Data
public class OrderRequest {

    // neu nhu day la GUESS thi se chuyen vao
    @Valid
    private OrderUserCreateRequest guest;
    //lay userId tu request
    private int userId;
    //lay voucherId tu request
    private int voucherId;
    @NotBlank(message = "INVALID_SHIP_ADDRESS")
    @Size(max = 255, message = "Địa chỉ giao hàng tối đa 255 ký tự")
    private String shipAddress;
    @NotNull(message = "Vui lòng chọn trạng thái đơn hàng")
    private OrderStatus status;
    @NotNull(message = Rules.MONEY_MSG)
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal totalAmount;
    @NotNull(message = "Vui lòng chọn phương thức thanh toán")
    private PaymentMethod orderType;
    @NotNull(message = "Vui lòng chọn trạng thái thanh toán")
    private PaymentStatus paymentStatus;
    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;
    private List<OrderDetailsRequest> item;
    private String transactionReference;


}
