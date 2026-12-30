package com.n3.mebe.payment.service;

import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;

import java.math.BigDecimal;

public interface IPaymentService {

    /** @param gatewayPayment thanh toán online đã xác nhận; null nếu COD */
    void savePayment(int orderId, BigDecimal amount, PaymentMethod method, GatewayPayment gatewayPayment);

    /** Đổi trạng thái thanh toán của đơn. Vài đơn cũ không có dòng thanh toán: bỏ qua. */
    void setStatus(int orderId, PaymentStatus status);

    /** Giao dịch này đã thành đơn hàng chưa. */
    boolean isRecorded(String gatewayTxnRef);
}
