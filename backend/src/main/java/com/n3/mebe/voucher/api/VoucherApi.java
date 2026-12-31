package com.n3.mebe.voucher.api;

import java.math.BigDecimal;

/** Cửa vào module voucher cho các module khác. */
public interface VoucherApi {

    /**
     * Kiểm tra voucher dùng được cho đơn có tạm tính {@code subtotal} và tính tiền giảm. Không trừ lượt.
     * @param userId id member, null nếu là khách vãng lai
     */
    VoucherDiscount quoteDiscount(int voucherId, BigDecimal subtotal, Integer userId);

    /** Như {@link #quoteDiscount} rồi trừ 1 lượt (nguyên tử). Phải chạy trong transaction đặt hàng. */
    VoucherDiscount applyForOrder(int voucherId, BigDecimal subtotal, Integer userId);
}
