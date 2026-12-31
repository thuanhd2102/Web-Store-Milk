package com.n3.mebe.payment.api;


import java.math.BigDecimal;

public interface PaymentApi {

    /** @param gatewayPayment thanh toán online đã xác nhận; null nếu COD */
    void savePayment(int orderId, BigDecimal amount, PaymentMethod method, GatewayPayment gatewayPayment);

    /** Đổi trạng thái thanh toán của đơn. Vài đơn cũ không có dòng thanh toán: bỏ qua. */
    void setStatus(int orderId, PaymentStatus status);

    /** Giao dịch này đã thành đơn hàng chưa. */
    boolean isRecorded(String gatewayTxnRef);
}
