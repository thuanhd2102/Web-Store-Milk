package com.n3.mebe.catalog.api;

import java.math.BigDecimal;

/** Sản phẩm hiện tại, đủ để tính tiền và chép vào đơn. */
public record ProductInfo(int productId, String name, String images, BigDecimal price, BigDecimal salePrice,
                          ProductStatus status, int quantity) {
}
