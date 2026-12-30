package com.n3.mebe.order.service.impl;

import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.voucher.service.VoucherUsage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderVoucherUsage implements VoucherUsage {

    private final IOrderRepository orderRepository;

    @Override
    public boolean hasUsed(int userId, String voucherCode) {
        return orderRepository.existsByVoucherVoucherCodeAndUserUserId(voucherCode, userId);
    }
}
