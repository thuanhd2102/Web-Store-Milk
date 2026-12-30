package com.n3.mebe.payment.dto.request;

import lombok.Data;

@Data
public class PaymentRequest {

    private String bankCode;
    private String type;
    private long amount;
}
