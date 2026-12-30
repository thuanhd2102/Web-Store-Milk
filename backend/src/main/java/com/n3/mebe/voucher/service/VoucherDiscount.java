package com.n3.mebe.voucher.service;

import com.n3.mebe.voucher.entity.Voucher;

import java.math.BigDecimal;

/** Kết quả áp voucher cho một đơn: voucher đã kiểm tra hợp lệ và số tiền được giảm. */
public record VoucherDiscount(Voucher voucher, BigDecimal discount) {
}
