package com.n3.mebe.catalog.dto.response;

/** Người đánh giá, chỉ gồm thông tin ai cũng được xem. */
public record ReviewerResponse(int id, String firstName, String lastName, String avatar) {
}
