package com.n3.mebe.payment.api;

import java.math.BigDecimal;

/**
 * Đơn đang chờ thanh toán, lưu Redis theo vnp_TxnRef.
 *
 * @param <T>     kiểu của đơn, do module đặt hàng quyết định
 * @param amount  số tiền đã gửi sang cổng (VND)
 * @param failure khác null: khách đã trả tiền nhưng không tạo được đơn, chờ hoàn tiền. Không thử tạo lại nữa.
 */
public record PendingPayment<T>(T order, BigDecimal amount, String failure) {

    public PendingPayment<T> failed(String reason) {
        return new PendingPayment<>(order, amount, reason);
    }
}
