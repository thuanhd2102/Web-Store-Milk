package com.n3.mebe.inventory.event;

/** Sản phẩm trên web vừa có hàng trở lại (từ 0 lên). Listener chạy sau khi commit. */
public record ProductBackInStockEvent(int productId) {
}
