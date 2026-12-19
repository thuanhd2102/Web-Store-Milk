package com.n3.mebe.payment.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.n3.mebe.shared.dto.TransactionStatusDTO;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderPricingService;
import com.n3.mebe.payment.dto.response.PaymentResponse;
import com.n3.mebe.payment.service.impl.VNPayService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class VnpayController {


    private final VNPayService paymentService;

    private final IOrderPricingService pricingService;


    @PreAuthorize("#request.guest != null or @access.isSelf(#request.userId)")
    @PostMapping("/create")
    ResponseEntity<?> createPayment(@Valid @RequestBody PlaceOrderRequest request) throws UnsupportedEncodingException, JsonProcessingException {
        // Số tiền gửi sang VNPay do server tính từ giá trong DB + voucher (không dùng totalAmount của client).
        // Báo giá cũng kiểm tra sơ bộ tồn kho để khách không trả tiền cho món đã hết.
        Integer userId = request.getGuest() != null ? null : request.getUserId();
        BigDecimal total = pricingService.quote(request, userId).total();

        PaymentResponse response = paymentService.createPaymentUrl(request, total);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @GetMapping("/payment_info")
    ResponseEntity<?> transaction(@RequestParam Map<String, String> params) {

        TransactionStatusDTO transactionStatusDTO = new TransactionStatusDTO();
        Map<String, String> vnp_Params = new HashMap<>(params);

        String vnp_SecureHash = vnp_Params.remove("vnp_SecureHash");

        // Build hash data
        String hashData = vnp_Params.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));


        String responseCode = vnp_Params.get("vnp_ResponseCode");
        if ("00".equals(responseCode)) {
                transactionStatusDTO.setStatus("Ok");
                transactionStatusDTO.setMessage("Successfully");
                transactionStatusDTO.setData(""); // Bạn có thể đặt dữ liệu cần thiết vào đây
            } else {
                transactionStatusDTO.setStatus("No");
                transactionStatusDTO.setMessage("Failed");
                transactionStatusDTO.setData(""); // Bạn có thể đặt dữ liệu cần thiết vào đây
            }


        return ResponseEntity.status(HttpStatus.OK).body(transactionStatusDTO);
    }
}
