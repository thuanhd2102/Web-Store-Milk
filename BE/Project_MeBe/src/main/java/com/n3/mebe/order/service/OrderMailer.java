package com.n3.mebe.order.service;

import com.n3.mebe.notification.dto.MailMessage;
import com.n3.mebe.notification.service.IMailService;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OrderMailer {

    private final IMailService mailService;

    private final IOrderDetailsRepository orderDetailsRepository;

    public void queueConfirmation(Order order) {
        Map<String, Object> props = new HashMap<>();
        props.put("firstName", order.getFirstName());
        props.put("lastName", order.getLastName());
        props.put("orderCode", order.getOrderCode());
        props.put("shipAddress", order.getShipAddress());
        props.put("orderDetails", orderDetailsRepository.findByOrderOrderId(order.getOrderId()));
        props.put("totalAmount", order.getTotalAmount());
        mailService.enqueue(new MailMessage(order.getEmail(), "XÁC NHẬN ĐƠN HÀNG ĐÃ ĐẶT", "orderVerify", props));
    }
}
