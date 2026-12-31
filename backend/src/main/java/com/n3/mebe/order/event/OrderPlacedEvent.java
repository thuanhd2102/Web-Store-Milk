package com.n3.mebe.order.event;

/**
 * Phát ra khi một đơn hàng được tạo. Listener nhận sau khi transaction commit, lỗi thì được chạy lại
 * (vd. gửi mail xác nhận), nên lỗi ở listener không làm hỏng việc đặt hàng.
 */
public record OrderPlacedEvent(int orderId) {
}
