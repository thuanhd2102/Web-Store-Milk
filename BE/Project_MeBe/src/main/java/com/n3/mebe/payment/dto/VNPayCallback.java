package com.n3.mebe.payment.dto;

import java.math.BigDecimal;

/** Nội dung VNPay gửi về. Chỉ tạo được sau khi chữ ký đã hợp lệ. */
public record VNPayCallback(String txnRef, String transactionNo, BigDecimal amount, boolean paid, String responseCode) {
}
