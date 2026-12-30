package com.n3.mebe.order.dto.response;

import com.n3.mebe.order.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Các đơn của một khách, đủ để hiện trang theo dõi đơn. */
public record OrderTrackingResponse(int userId, List<TrackedOrder> order) {

    public record TrackedOrder(int orderId, OrderStatus status, Instant createdAt, List<TrackedItem> items) {
    }

    public record TrackedItem(int odId, TrackedProduct product, int quantity, BigDecimal price, BigDecimal salePrice) {
    }

    public record TrackedProduct(int productId, String slug, String name, String images) {
    }
}
