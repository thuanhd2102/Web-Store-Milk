package com.n3.mebe.order.service.impl;

import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.dto.PendingPayment;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.service.IPaymentService;
import com.n3.mebe.payment.service.VNPayService;
import com.n3.mebe.shared.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Biến kết quả thanh toán VNPay thành đơn hàng. URL quay về (trình duyệt) và IPN (server VNPay) cùng gọi vào đây,
 * gọi bao nhiêu lần, theo thứ tự nào, cùng lúc hay không thì cũng chỉ ra một đơn.
 *
 * Không đặt @Transactional ở đây: placeOrder phải commit/rollback xong rồi mới hỏi lại DB xem đơn đã có chưa.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VNPayCheckoutService {

    public enum Status {
        /** Vừa tạo đơn. */
        CONFIRMED,
        /** Lần gọi trước đã tạo đơn rồi. */
        ALREADY_CONFIRMED,
        /** Khách huỷ hoặc thanh toán không thành công, chưa mất tiền. */
        NOT_PAID,
        /** Khách ĐÃ trả tiền nhưng không tạo được đơn (vd. vừa hết hàng): cần hoàn tiền. */
        REFUND_REQUIRED,
        INVALID_SIGNATURE,
        INVALID_AMOUNT,
        /** Không có đơn chờ thanh toán ứng với mã giao dịch (sai mã hoặc đã hết hạn). */
        NOT_FOUND
    }

    public record Result(Status status, String message) {
    }

    private final VNPayService vnPayService;

    private final IOrderService orderService;

    private final IPaymentService paymentService;

    public Result confirm(Map<String, String> params) {
        VNPayCallback callback = vnPayService.verify(params).orElse(null);
        if (callback == null) {
            log.warn("VNPay: chữ ký không hợp lệ, bỏ qua");
            return new Result(Status.INVALID_SIGNATURE, "Invalid payment signature");
        }
        String txnRef = callback.txnRef();
        if (paymentService.isRecorded(txnRef)) {
            return new Result(Status.ALREADY_CONFIRMED, null);
        }
        PendingPayment<PlaceOrderRequest> pending = vnPayService.findPending(txnRef, PlaceOrderRequest.class).orElse(null);
        if (pending == null) {
            if (callback.paid()) {
                logRefund(callback, "không còn đơn chờ thanh toán");
            }
            return new Result(Status.NOT_FOUND, "Payment information not found or expired");
        }
        if (callback.amount().compareTo(pending.amount()) != 0) {
            log.error("VNPay: số tiền không khớp (txnRef={}, nhận={}, cần={})", txnRef, callback.amount(), pending.amount());
            return new Result(Status.INVALID_AMOUNT, "Invalid payment amount");
        }
        if (!callback.paid()) {
            log.info("VNPay: thanh toán không thành công (txnRef={}, code={})", txnRef, callback.responseCode());
            return new Result(Status.NOT_PAID, "Payment failed");
        }
        if (pending.failure() != null) {
            return new Result(Status.REFUND_REQUIRED, pending.failure());
        }
        return createOrder(callback, pending);
    }

    private Result createOrder(VNPayCallback callback, PendingPayment<PlaceOrderRequest> pending) {
        String txnRef = callback.txnRef();
        try {
            orderService.placeOrder(pending.order(), PaymentMethod.VNPAY,
                    new GatewayPayment(txnRef, callback.transactionNo(), callback.amount()));
        } catch (RuntimeException e) {
            // Lần gọi song song đã tạo đơn trước: lần này đụng unique index, hoặc thấy hết hàng/hết lượt voucher
            // do chính lần kia vừa lấy. Transaction của lần này đã rollback nên không trừ kho 2 lần.
            if (paymentService.isRecorded(txnRef)) {
                return new Result(Status.ALREADY_CONFIRMED, null);
            }
            if (e instanceof AppException app) {
                String reason = app.getErrorCode().getMessage();
                logRefund(callback, app.getErrorCode().name());
                vnPayService.markFailed(txnRef, pending, reason);
                return new Result(Status.REFUND_REQUIRED, reason);
            }
            throw e; // Lỗi tạm thời (DB...): giữ đơn chờ để VNPay gọi lại IPN
        }
        vnPayService.removePending(txnRef);
        return new Result(Status.CONFIRMED, null);
    }

    private static void logRefund(VNPayCallback callback, String reason) {
        log.error("CẦN HOÀN TIỀN VNPay: txnRef={}, transactionNo={}, amount={}, lý do={}",
                callback.txnRef(), callback.transactionNo(), callback.amount(), reason);
    }
}
