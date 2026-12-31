package com.n3.mebe.order.listener;

import com.n3.mebe.order.event.OrderPlacedEvent;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.OrderMailer;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Ghi mail xác nhận vào hộp thư đi sau khi đơn đã lưu, ở luồng khác nên khách không phải chờ.
 * Event được ghi cùng transaction với đơn: có đơn là chắc chắn có event, và event chạy lại tới khi tạo được mail.
 */
@Component
@RequiredArgsConstructor
public class OrderPlacedMailListener {

    private final IOrderRepository orderRepository;

    private final OrderMailer orderMailer;

    @ApplicationModuleListener
    public void onOrderPlaced(OrderPlacedEvent event) {
        orderRepository.findById(event.orderId()).ifPresent(orderMailer::queueConfirmation);
    }
}
