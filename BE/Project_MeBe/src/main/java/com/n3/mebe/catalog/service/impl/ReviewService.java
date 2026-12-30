package com.n3.mebe.catalog.service.impl;

import com.n3.mebe.catalog.dto.request.ReviewRequest;
import com.n3.mebe.catalog.dto.response.ReviewResponse;
import com.n3.mebe.catalog.entity.Review;
import com.n3.mebe.catalog.mapper.ReviewMapper;
import com.n3.mebe.catalog.repository.IReviewRepository;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.catalog.service.IReviewService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.service.IUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Luôn trả DTO: trả thẳng entity thì JSON kéo theo cả User, có hash mật khẩu. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService implements IReviewService {

    private final IReviewRepository reviewRepository;

    private final IUserService userService;

    private final IProductService productService;

    private final ReviewMapper reviewMapper;

    @Override
    @Transactional
    public ReviewResponse addReview(ReviewRequest request) {
        Review review = new Review();
        review.setUser(userService.getUserById(request.getUserId()));
        review.setProduct(productService.getProductById(request.getProductId()));
        review.setRate(request.getRate());
        review.setComment(request.getComment());
        Instant now = Instant.now();
        review.setCreateAt(now);
        review.setUpdateAt(now);
        return reviewMapper.toResponse(reviewRepository.save(review));
    }

    @Override
    @Transactional
    public ReviewResponse updateReview(int id, ReviewRequest request) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.REVIEW_NOT_FOUND));
        review.setRate(request.getRate());
        review.setComment(request.getComment());
        review.setUpdateAt(Instant.now());
        return reviewMapper.toResponse(reviewRepository.save(review));
    }

    @Override
    @Transactional
    public void deleteReview(int id) {
        reviewRepository.deleteById(id);
    }

    @Override
    public List<ReviewResponse> getReviewResponseByUserId(int userId) {
        return reviewRepository.findByUserUserId(userId).stream().map(reviewMapper::toResponse).toList();
    }

    @Override
    public List<ReviewResponse> getReviewResponseByProductId(int productId) {
        return reviewRepository.findByProductProductId(productId).stream().map(reviewMapper::toResponse).toList();
    }
}
