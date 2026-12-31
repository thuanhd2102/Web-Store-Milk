package com.n3.mebe.inventory.dto;

import com.n3.mebe.catalog.api.ProductStatus;

public record StockRow(int productId, String name, String images, ProductStatus status, int onHand, int minStock) {
}
