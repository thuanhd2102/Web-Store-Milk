package com.n3.mebe.order.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;
import com.n3.mebe.order.dto.request.OrderDetailsRequest;

import lombok.Data;


import java.util.List;


@Data
public class OrderRefundRequest {

    String email;
    @NotBlank(message = "Vui lòng nhập mã đơn hàng")
    private String orderCode;
    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;
    @NotNull(message = Rules.MONEY_MSG)
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal totalAmount;
    @NotNull(message = "INVALID_ORDER_ITEM")
    @Valid
    private List<OrderDetailsRequest> orderDetails;

}
