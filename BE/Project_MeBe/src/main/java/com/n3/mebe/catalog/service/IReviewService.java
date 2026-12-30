package com.n3.mebe.catalog.service;

import com.n3.mebe.catalog.dto.request.ReviewRequest;
import com.n3.mebe.catalog.dto.response.ReviewResponse;

import java.util.List;

public interface IReviewService {

    List<ReviewResponse> getReviewResponseByUserId(int userId);

    List<ReviewResponse> getReviewResponseByProductId(int productId);

    ReviewResponse addReview(ReviewRequest request);

    ReviewResponse updateReview(int id, ReviewRequest request);

    void deleteReview(int id);
}
