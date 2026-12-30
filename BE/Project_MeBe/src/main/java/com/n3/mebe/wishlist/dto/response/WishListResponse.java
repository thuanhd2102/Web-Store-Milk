package com.n3.mebe.wishlist.dto.response;

import java.math.BigDecimal;
import com.n3.mebe.wishlist.entity.WishListStatus;

import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import lombok.Data;

import java.time.Instant;

@Data
public class WishListResponse {

    private WishListUserResponse user;
    private ProductResponse product;

    private WishListStatus status;
    private int quantity;
    private BigDecimal totalAmount;
    private Instant estimatedDate;
    private Instant createdAt;
    private Instant updatedAt;
}
