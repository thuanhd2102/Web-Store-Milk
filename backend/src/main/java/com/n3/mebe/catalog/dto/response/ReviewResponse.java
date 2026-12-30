package com.n3.mebe.catalog.dto.response;

import java.time.Instant;

public record ReviewResponse(int reviewId, ReviewerResponse user, ProductSummaryResponse product, String rate,
                             String comment, Instant createAt, Instant updateAt) {
}
