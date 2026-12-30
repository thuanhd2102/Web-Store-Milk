package com.n3.mebe.order.security;

import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.shared.security.OwnershipResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Chủ của đơn hàng theo mã đơn (orderCode). SpEL: {@code @access.can('...', 'order-code', #id)}. */
@Component
@RequiredArgsConstructor
public class OrderCodeOwnershipResolver implements OwnershipResolver {

    private final IOrderRepository repository;

    @Override
    public String resourceType() {
        return "order-code";
    }

    @Override
    public Optional<Integer> ownerOf(Object resourceId) {
        if (resourceId == null) return Optional.empty();
        return repository.findOwnerIdByOrderCode(resourceId.toString());
    }
}
