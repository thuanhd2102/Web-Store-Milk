package com.n3.mebe.payment.dto;

import java.math.BigDecimal;

/**
 * Một lần thanh toán online đã được cổng thanh toán xác nhận (đã kiểm tra chữ ký).
 *
 * @param txnRef        mã giao dịch của mình (vnp_TxnRef), duy nhất cho mỗi lần thanh toán
 * @param transactionNo mã giao dịch phía cổng (vnp_TransactionNo), cần khi tra soát/hoàn tiền
 * @param amount        số tiền khách đã trả (VND)
 */
public record GatewayPayment(String txnRef, String transactionNo, BigDecimal amount) {
}
