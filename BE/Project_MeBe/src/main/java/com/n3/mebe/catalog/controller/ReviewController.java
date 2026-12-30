package com.n3.mebe.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.catalog.dto.request.ReviewRequest;
import com.n3.mebe.catalog.dto.response.ReviewResponse;
import com.n3.mebe.catalog.service.IReviewService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final IReviewService reviewService;

    @PreAuthorize("hasAuthority('review:create') and @access.isSelf(#request.userId)")
    @PostMapping({"/api/v1/reviews", "/review/create"})
    ReviewResponse create(@Valid @RequestBody ReviewRequest request) {
        return reviewService.addReview(request);
    }

    @PreAuthorize("@access.can('review:manage', 'review', #id)")
    @PutMapping({"/api/v1/reviews/{id}", "/review/update/reviewId={id}"})
    ReviewResponse update(@PathVariable("id") int id, @Valid @RequestBody ReviewRequest request) {
        return reviewService.updateReview(id, request);
    }

    @PreAuthorize("@access.can('review:manage', 'review', #id)")
    @DeleteMapping({"/api/v1/reviews/{id}", "/review/delete/reviewId={id}"})
    String delete(@PathVariable("id") int id) {
        reviewService.deleteReview(id);
        return "Deleted";
    }

    @GetMapping({"/api/v1/reviews/user/{id}", "/review/userId={id}"})
    List<ReviewResponse> getReviewByUserId(@PathVariable("id") int id) {
        return reviewService.getReviewResponseByUserId(id);
    }

    @GetMapping({"/api/v1/reviews/product/{id}", "/review/productId={id}"})
    List<ReviewResponse> getReviewByProductId(@PathVariable("id") int id) {
        return reviewService.getReviewResponseByProductId(id);
    }

}
