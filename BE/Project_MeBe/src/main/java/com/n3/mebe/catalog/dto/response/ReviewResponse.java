package com.n3.mebe.catalog.dto.response;

import java.util.Date;

public record ReviewResponse(int reviewId, ReviewerResponse user, ProductSummaryResponse product, String rate,
                             String comment, Date createAt, Date updateAt) {
}
