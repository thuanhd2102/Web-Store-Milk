package com.n3.mebe.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.catalog.dto.request.ReviewRequest;
import com.n3.mebe.catalog.dto.response.ReviewResponse;
import com.n3.mebe.catalog.entity.Review;
import com.n3.mebe.catalog.service.IReviewService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/review")
@RequiredArgsConstructor
public class ReviewController {

    private final IReviewService reviewService;

    @PreAuthorize("hasAuthority('review:create') and @access.isSelf(#request.userId)")
    @PostMapping("/create")
    Review create(@Valid @RequestBody ReviewRequest request) {
        return reviewService.addReview(request);
    }

    @PreAuthorize("@access.can('review:manage', 'review', #id)")
    @PutMapping("/update/reviewId={id}")
    Review update(@PathVariable("id") int id, @Valid @RequestBody ReviewRequest request) {
        return reviewService.updateReview(id, request);
    }

    @PreAuthorize("@access.can('review:manage', 'review', #id)")
    @DeleteMapping("/delete/reviewId={id}")
    String delete(@PathVariable("id") int id) {
        reviewService.deleteReview(id);
        return "Deleted";
    }

    @GetMapping("/userId={id}")
    List<ReviewResponse> getReviewByUserId(@PathVariable("id") int id) {
        return reviewService.getReviewResponseByUserId(id);
    }

    @GetMapping("/productId={id}")
    List<ReviewResponse> getReviewByProductId(@PathVariable("id") int id) {
        return reviewService.getReviewResponseByProductId(id);
    }

}
