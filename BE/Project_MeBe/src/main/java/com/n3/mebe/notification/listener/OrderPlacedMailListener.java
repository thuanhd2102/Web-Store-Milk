package com.n3.mebe.notification.listener;

import com.n3.mebe.notification.service.ISendMailService;
import com.n3.mebe.order.event.OrderPlacedEvent;
import com.n3.mebe.order.repository.IOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Gửi mail xác nhận đơn hàng SAU khi transaction đặt hàng commit.
 * Đơn bị rollback thì không có mail; SMTP lỗi thì chỉ ghi log, đơn vẫn giữ nguyên.
 * (Giai đoạn C4 sẽ chuyển sang @ApplicationModuleListener chạy bất đồng bộ, lưu bền event.)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPlacedMailListener {

    private final IOrderRepository orderRepository;

    private final ISendMailService sendMailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onOrderPlaced(OrderPlacedEvent event) {
        try {
            orderRepository.findById(event.orderId())
                    .ifPresent(sendMailService::createSendEmailVerifyOrder);
        } catch (RuntimeException e) {
            log.error("Không gửi được mail xác nhận cho đơn {}", event.orderId(), e);
        }
    }
}
