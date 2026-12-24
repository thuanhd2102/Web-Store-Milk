package com.n3.mebe.wishlist.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;
import lombok.Data;

import java.util.Date;
@Data
public class WishListRequest {

    private int userId;
    @Min(value = 1, message = "INVALID_ORDER_ITEM")
    private int productId;
    @Min(value = 1, message = "Số lượng phải lớn hơn 0")
    private int quantity;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal totalAmount;

}
