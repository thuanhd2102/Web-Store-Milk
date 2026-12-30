package com.n3.mebe.order.security;

import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.shared.security.OwnershipResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Chủ của đơn hàng theo orderId. SpEL: {@code @access.can('...', 'order', #id)}. */
@Component
@RequiredArgsConstructor
public class OrderOwnershipResolver implements OwnershipResolver {

    private final IOrderRepository repository;

    @Override
    public String resourceType() {
        return "order";
    }

    @Override
    public Optional<Integer> ownerOf(Object resourceId) {
        if (resourceId == null) return Optional.empty();
        return repository.findOwnerIdById(Integer.parseInt(resourceId.toString()));
    }
}
