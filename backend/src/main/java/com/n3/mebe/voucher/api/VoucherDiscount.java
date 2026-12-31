package com.n3.mebe.voucher.api;

import java.math.BigDecimal;

/** Kết quả áp voucher cho một đơn: voucher đã kiểm tra hợp lệ và số tiền được giảm. */
public record VoucherDiscount(int voucherId, String voucherCode, BigDecimal discount) {
}
