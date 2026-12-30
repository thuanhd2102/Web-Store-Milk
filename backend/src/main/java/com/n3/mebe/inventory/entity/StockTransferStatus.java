package com.n3.mebe.inventory.entity;

public enum StockTransferStatus {
    /** Mới tạo, chưa trừ kho. */
    DRAFT,
    /** Đã trừ kho đi, hàng đang trên đường. */
    SHIPPED,
    RECEIVED,
    CANCELLED
}
