package com.n3.mebe.catalog.event;

/** Phát trong cùng transaction tạo sản phẩm: module inventory ghi tồn đầu vào kho online. */
public record ProductCreatedEvent(int productId, int openingQuantity) {
}
