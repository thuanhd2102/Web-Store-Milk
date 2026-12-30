package com.n3.mebe.order.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Hoàn cả đơn. Hàng và số tiền lấy từ đơn đã lưu, không nhận từ client. */
@Data
public class OrderRefundRequest {

    @NotBlank(message = "Vui lòng nhập mã đơn hàng")
    private String orderCode;
    @Size(max = 200, message = "Ghi chú tối đa 200 ký tự")
    private String note;
}
