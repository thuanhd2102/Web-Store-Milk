package com.n3.mebe.payment.service;

import com.n3.mebe.order.entity.Order;
import com.n3.mebe.payment.dto.GatewayPayment;

public interface IPaymentService {

    /** @param gatewayPayment thanh toán online đã xác nhận; null nếu COD */
    void savePayment(Order order, GatewayPayment gatewayPayment);

    void setStatusPayment(Order order);
}
