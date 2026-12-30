package com.n3.mebe.voucher.dto.request;

import jakarta.validation.constraints.*;
import com.n3.mebe.shared.validation.Rules;
import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDate;


@Data
public class VoucherRequest {

    @Size(max = 50, message = "Mã khuyến mãi tối đa 50 ký tự")
    private String code;
    @NotNull(message = "Vui lòng chọn loại giảm giá")
    @Pattern(regexp = "Percentage|Fixed Amount", message = "Loại giảm giá phải là Percentage hoặc Fixed Amount")
    private String discountType;
    @Min(value = 1, message = "Mức giảm phải lớn hơn 0")
    @Max(value = 99_999_999, message = Rules.MONEY_MSG)
    private int discountValue;
    private String name;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal cost;
    @Min(value = 0, message = "Số lượt không thể âm")
    private float quantity;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal minimumApply;
    @DecimalMin(value = "0", message = Rules.MONEY_MSG)
    @DecimalMax(value = Rules.MONEY_MAX, message = Rules.MONEY_MSG)
    private BigDecimal maxDiscount;
    private boolean isActive;
    private boolean isPublic;

    @JsonFormat(pattern = "dd/MM/yyyy") //format date
    private LocalDate startDate;

    @JsonFormat(pattern = "dd/MM/yyyy") //format date
    private LocalDate endDate;

    @JsonIgnore
    @AssertTrue(message = "Mức giảm theo phần trăm tối đa là 100")
    public boolean isPercentageValid() {
        return !"Percentage".equals(discountType) || discountValue <= 100;
    }

    @JsonIgnore
    @AssertTrue(message = "Ngày kết thúc phải sau ngày bắt đầu")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}
