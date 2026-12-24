package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;

import lombok.Data;

@Data
public class OrderDetailsRequest {

    //Chi lay ve Id
    @Min(value = 1, message = "INVALID_ORDER_ITEM")
    private int productId;
    @Min(value = 1, message = "INVALID_ORDER_ITEM")
    private int quantity;
    @NotNull(message = Rules.MONEY_MSG)
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal price;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal salePrice;

}
