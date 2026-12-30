package com.n3.mebe.user.security;

import com.n3.mebe.user.repository.IAddressRepository;
import com.n3.mebe.shared.security.OwnershipResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Chủ của địa chỉ theo addressId. SpEL: {@code @access.can('...', 'address', #id)}. */
@Component
@RequiredArgsConstructor
public class AddressOwnershipResolver implements OwnershipResolver {

    private final IAddressRepository repository;

    @Override
    public String resourceType() {
        return "address";
    }

    @Override
    public Optional<Integer> ownerOf(Object resourceId) {
        if (resourceId == null) return Optional.empty();
        return repository.findOwnerIdById(Integer.parseInt(resourceId.toString()));
    }
}
