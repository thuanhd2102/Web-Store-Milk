package com.n3.mebe.payment.api;

import com.n3.mebe.shared.idempotency.IdempotencyToken;
import tools.jackson.core.JacksonException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/** Cổng VNPay: tạo link thanh toán, kiểm tra dữ liệu trả về, giữ đơn đang chờ thanh toán. */
public interface VNPayGateway {

    /** Link đã tạo với cùng khoá, còn hạn. Cùng khoá mà nội dung đơn khác: IDEMPOTENCY_KEY_REUSED. */
    Optional<PaymentResponse> findPaymentUrl(IdempotencyToken token);

    /**
     * @param order       đơn khách đang đặt, giữ nguyên vẹn để tạo đơn sau khi trả tiền; module này không đọc nội dung
     * @param totalAmount do server tính, không lấy từ client
     * @param idempotency null nếu client không gửi khoá
     */
    PaymentResponse createPaymentUrl(Object order, BigDecimal totalAmount, IdempotencyToken idempotency) throws JacksonException;

    /**
     * Kiểm tra chữ ký rồi mới đọc nội dung. Rỗng nếu chữ ký sai/thiếu, sai mã website hoặc thiếu dữ liệu:
     * khi đó KHÔNG được tin bất kỳ tham số nào trong request.
     */
    Optional<VNPayCallback> verify(Map<String, String> requestParams);

    /** @param orderType kiểu của đơn đã đưa vào createPaymentUrl */
    <T> Optional<PendingPayment<T>> findPending(String txnRef, Class<T> orderType);

    void markFailed(String txnRef, PendingPayment<?> pending, String reason);

    void removePending(String txnRef);
}
