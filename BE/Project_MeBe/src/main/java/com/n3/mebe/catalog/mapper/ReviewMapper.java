package com.n3.mebe.catalog.mapper;

import com.n3.mebe.catalog.dto.response.ReviewResponse;
import com.n3.mebe.catalog.dto.response.ReviewerResponse;
import com.n3.mebe.catalog.entity.Review;
import com.n3.mebe.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReviewMapper {

    private final ProductMapper productMapper;

    public ReviewResponse toResponse(Review review) {
        User user = review.getUser();
        ReviewerResponse reviewer = user == null ? null
                : new ReviewerResponse(user.getUserId(), user.getFirstName(), user.getLastName(), user.getAvatar());
        return new ReviewResponse(review.getReviewId(), reviewer, productMapper.toSummary(review.getProduct()),
                review.getRate(), review.getComment(), review.getCreateAt(), review.getUpdateAt());
    }
}
