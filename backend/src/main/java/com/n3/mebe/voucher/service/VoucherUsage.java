package com.n3.mebe.voucher.service;

/**
 * Khách đã dùng mã này cho đơn nào chưa. Module voucher chỉ nêu câu hỏi, module order (nơi biết các đơn) trả lời,
 * nhờ vậy voucher không phụ thuộc ngược vào order.
 */
public interface VoucherUsage {

    boolean hasUsed(int userId, String voucherCode);
}
