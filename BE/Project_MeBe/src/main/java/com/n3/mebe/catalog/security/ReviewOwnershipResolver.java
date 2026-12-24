package com.n3.mebe.catalog.security;

import com.n3.mebe.catalog.repository.IReviewRepository;
import com.n3.mebe.shared.security.OwnershipResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Người viết đánh giá theo reviewId. SpEL: {@code @access.can('...', 'review', #id)}. */
@Component
@RequiredArgsConstructor
public class ReviewOwnershipResolver implements OwnershipResolver {

    private final IReviewRepository repository;

    @Override
    public String resourceType() {
        return "review";
    }

    @Override
    public Optional<Integer> ownerOf(Object resourceId) {
        if (resourceId == null) return Optional.empty();
        return repository.findOwnerIdById(Integer.parseInt(resourceId.toString()));
    }
}
