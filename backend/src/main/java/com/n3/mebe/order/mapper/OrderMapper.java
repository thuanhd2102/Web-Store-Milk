package com.n3.mebe.order.mapper;

import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.entity.Order;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public OrderResponse toResponse(Order order) {
        OrderResponse response = new OrderResponse();
        response.setOrderId(order.getOrderId());
        response.setFirstName(order.getFirstName());
        response.setLastName(order.getLastName());
        response.setEmail(order.getEmail());
        response.setPhoneNumber(order.getPhoneNumber());
        response.setOrderCode(order.getOrderCode());
        response.setShipAddress(order.getShipAddress());
        response.setStatus(order.getStatus());
        response.setSubtotal(order.getSubtotal());
        response.setDiscountAmount(order.getDiscountAmount());
        response.setShippingFee(order.getShippingFee());
        response.setTotalAmount(order.getTotalAmount());
        response.setVoucherCode(order.getVoucherCode());
        response.setOrderType(order.getOrderType());
        response.setPaymentStatus(order.getPaymentStatus());
        response.setNote(order.getNote());
        response.setCreatedAt(order.getCreatedAt());
        response.setUpdatedAt(order.getUpdatedAt());
        response.setVoucherId(order.getVoucherId());
        response.setUserId(order.getUserId());
        return response;
    }
}
