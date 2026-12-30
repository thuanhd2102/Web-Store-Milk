package com.n3.mebe.order.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;


import tools.jackson.core.JacksonException;
import com.n3.mebe.shared.web.RateLimit;
import com.n3.mebe.shared.dto.TransactionStatusDTO;
import com.n3.mebe.shared.idempotency.IdempotencyToken;
import com.n3.mebe.shared.idempotency.IdempotencyTokenFactory;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.payment.dto.response.PaymentResponse;
import com.n3.mebe.order.service.impl.VNPayCheckoutService;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.service.VNPayService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class VnpayController {


    private final VNPayService paymentService;

    private final IOrderPricingService pricingService;

    private final VNPayCheckoutService checkoutService;

    private final IdempotencyTokenFactory idempotencyFactory;


    @PreAuthorize("#request.guest != null or @access.isSelf(#request.userId)")
    @RateLimit(name = "checkout", max = 20)
    @PostMapping({"/api/v1/payments/vnpay", "/api/payment/create"})
    ResponseEntity<?> createPayment(
            @Valid @RequestBody PlaceOrderRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) throws JacksonException {
        // Số tiền gửi sang VNPay do server tính từ giá trong DB + voucher (không dùng totalAmount của client).
        // Báo giá cũng kiểm tra sơ bộ tồn kho để khách không trả tiền cho món đã hết.
        Integer userId = request.getGuest() != null ? null : request.getUserId();
        IdempotencyToken idempotency = idempotencyFactory.create(idempotencyKey, userId, request).orElse(null);
        if (idempotency != null) {
            // Bấm lại cùng một lần đặt hàng: trả đúng link cũ, khách không thể trả tiền cho 2 link
            PaymentResponse existing = paymentService.findPaymentUrl(idempotency).orElse(null);
            if (existing != null) {
                return ResponseEntity.ok(existing);
            }
        }
        BigDecimal total = pricingService.quote(request, userId).total();

        PaymentResponse response = paymentService.createPaymentUrl(request, total, idempotency);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/api/payment/payment_info")
    ResponseEntity<?> transaction(@RequestParam Map<String, String> params) {

        TransactionStatusDTO transactionStatusDTO = new TransactionStatusDTO();
        boolean paid = paymentService.verify(params).map(VNPayCallback::paid).orElse(false);
        transactionStatusDTO.setStatus(paid ? "Ok" : "No");
        transactionStatusDTO.setMessage(paid ? "Successfully" : "Failed");
        transactionStatusDTO.setData("");
        return ResponseEntity.status(HttpStatus.OK).body(transactionStatusDTO);
    }

    /**
     * IPN: server VNPay gọi thẳng vào đây (công khai, xác thực bằng chữ ký), kể cả khi khách đóng trình duyệt giữa chừng.
     * VNPay đòi đúng JSON {RspCode, Message} nên ghi thẳng response, không qua GlobalResponseAdvice.
     * RspCode 00/02: đã ghi nhận, VNPay ngừng gọi. Mã khác: VNPay sẽ gọi lại.
     */
    @GetMapping("/api/payment/vnpay_ipn")
    void ipn(@RequestParam Map<String, String> params, HttpServletResponse response) throws IOException {
        String code;
        String message;
        try {
            switch (checkoutService.confirm(params).status()) {
                // REFUND_REQUIRED: gọi lại cũng không khác, đã ghi log để hoàn tiền
                case CONFIRMED, NOT_PAID, REFUND_REQUIRED -> { code = "00"; message = "Confirm Success"; }
                case ALREADY_CONFIRMED -> { code = "02"; message = "Order already confirmed"; }
                case NOT_FOUND -> { code = "01"; message = "Order not found"; }
                case INVALID_AMOUNT -> { code = "04"; message = "Invalid amount"; }
                case INVALID_SIGNATURE -> { code = "97"; message = "Invalid signature"; }
                default -> { code = "99"; message = "Unknown error"; }
            }
        } catch (RuntimeException e) {
            log.error("Lỗi xử lý IPN VNPay (txnRef={})", params.get("vnp_TxnRef"), e);
            code = "99";
            message = "Unknown error";
        }
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"RspCode\":\"" + code + "\",\"Message\":\"" + message + "\"}");
    }
}
