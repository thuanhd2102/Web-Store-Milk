package com.n3.mebe.payment.dto;

import com.n3.mebe.order.dto.request.PlaceOrderRequest;

import java.math.BigDecimal;

/**
 * Đơn đang chờ thanh toán, lưu Redis theo vnp_TxnRef.
 *
 * @param amount  số tiền đã gửi sang cổng (VND)
 * @param failure khác null: khách đã trả tiền nhưng không tạo được đơn, chờ hoàn tiền. Không thử tạo lại nữa.
 */
public record PendingPayment(PlaceOrderRequest order, BigDecimal amount, String failure) {

    public PendingPayment failed(String reason) {
        return new PendingPayment(order, amount, reason);
    }
}
