package com.n3.mebe.inventory.entity;

public enum StockMovementType {
    /** Tồn lúc bắt đầu dùng sổ kho, hoặc lúc tạo sản phẩm. */
    OPENING,
    RECEIPT,
    DISPOSAL,
    COUNT,
    SALE,
    SALE_RETURN,
    TRANSFER_OUT,
    TRANSFER_IN,
    /** Huỷ phiếu đã xuất: hàng quay về kho đi. */
    TRANSFER_RETURN
}
