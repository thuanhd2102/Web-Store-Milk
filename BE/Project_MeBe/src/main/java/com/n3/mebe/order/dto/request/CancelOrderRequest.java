package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CancelOrderRequest {
    @Size(max = 200, message = "Lý do huỷ tối đa 200 ký tự")
    private String note;
}
