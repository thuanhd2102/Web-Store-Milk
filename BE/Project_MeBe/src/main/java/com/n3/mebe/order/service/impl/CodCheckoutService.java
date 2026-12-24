package com.n3.mebe.order.service.impl;

import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.shared.idempotency.IdempotencyToken;
import com.n3.mebe.shared.idempotency.IdempotencyTokenFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Đặt hàng COD, bấm nhiều lần với cùng Idempotency-Key chỉ ra một đơn (lần sau nhận lại đúng đơn đó).
 *
 * Không đặt @Transactional ở đây: placeOrder phải commit/rollback xong rồi mới hỏi lại DB xem đơn đã có chưa.
 */
@Service
@RequiredArgsConstructor
public class CodCheckoutService {

    private final IOrderService orderService;

    private final IOrderRepository orderRepository;

    private final IdempotencyTokenFactory idempotencyFactory;

    public Order place(PlaceOrderRequest request, String idempotencyKey) {
        Integer userId = request.getGuest() != null ? null : request.getUserId();
        IdempotencyToken token = idempotencyFactory.create(idempotencyKey, userId, request).orElse(null);
        if (token == null) {
            return orderService.placeOrder(request, PaymentMethod.COD, null, null);
        }
        Optional<Order> existing = findExisting(token);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            return orderService.placeOrder(request, PaymentMethod.COD, null, token);
        } catch (RuntimeException e) {
            // Lần bấm song song đã tạo đơn trước: lần này đụng unique index, hoặc thấy hết hàng do chính lần kia vừa lấy.
            // Transaction của lần này đã rollback nên không trừ kho 2 lần.
            return findExisting(token).orElseThrow(() -> e);
        }
    }

    private Optional<Order> findExisting(IdempotencyToken token) {
        Optional<Order> order = orderRepository.findByIdempotencyKey(token.key());
        order.ifPresent(o -> token.requireSameRequest(o.getIdempotencyFingerprint()));
        return order;
    }
}
