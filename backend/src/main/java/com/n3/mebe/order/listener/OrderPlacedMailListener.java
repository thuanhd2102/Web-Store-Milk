package com.n3.mebe.order.listener;

import com.n3.mebe.order.event.OrderPlacedEvent;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.OrderMailer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Ghi mail xác nhận vào hộp thư đi TRONG transaction đặt hàng: có đơn là chắc chắn có mail, đơn rollback thì mail mất theo.
 * Việc gửi thật do module notification làm sau, SMTP hỏng không ảnh hưởng tới đơn.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPlacedMailListener {

    private final IOrderRepository orderRepository;

    private final OrderMailer orderMailer;

    @EventListener
    public void onOrderPlaced(OrderPlacedEvent event) {
        try {
            orderRepository.findById(event.orderId()).ifPresent(orderMailer::queueConfirmation);
        } catch (RuntimeException e) {
            log.error("Không tạo được mail xác nhận cho đơn {}", event.orderId(), e);
        }
    }
}
