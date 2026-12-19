package com.n3.mebe.order.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.n3.mebe.shared.dto.TransactionStatusDTO;
import com.n3.mebe.order.dto.request.CancelOrderRequest;
import com.n3.mebe.order.dto.request.OrderRefundRequest;
import com.n3.mebe.order.dto.request.OrderRequest;
import com.n3.mebe.order.dto.request.OrderStatusRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.order.service.IOrderDetailsService;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.payment.service.impl.VNPayService;
import com.n3.mebe.shared.exception.AppException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class OrderController {

    private final IOrderService orderService;

    private final IOrderDetailsService orderDetailsService;

    private final VNPayService vnPayService;

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    // Không để final: lombok.copyableAnnotations không phải lúc nào cũng chép @Value sang constructor
    // (vd. đường dẫn project có dấu cách trên Windows) -> app không khởi động được
    @Value("${app.frontend-url}")
    private String frontendUrl;

    /**
     * Request from Client
     *
     */





    // Create order vnpay
    @GetMapping("/create_vnpay")
    public void createOrderByVNPay(
            @RequestParam Map<String, String> vnp_Params,
            @RequestParam("orderRequestId") String orderRequestId,
            HttpServletResponse response) throws IOException {

        // Lấy PlaceOrderRequest đã lưu lúc tạo link thanh toán
        String orderRequestKey = "orderRequest:" + orderRequestId;
        String orderRequestJson = stringRedisTemplate.opsForValue().get(orderRequestKey);
        if (orderRequestJson == null) {
            response.sendRedirect(frontendUrl + "/order-error?message=Order request not found or expired");
            return;
        }

        PlaceOrderRequest orderRequest;
        try {
            orderRequest = objectMapper.readValue(orderRequestJson, PlaceOrderRequest.class);
        } catch (JsonProcessingException e) {
            response.sendRedirect(frontendUrl + "/order-error?message=Failed to parse order request");
            return;
        }

        String paymentId = vnp_Params.get("vnp_TxnRef");
        String transactionReference = vnp_Params.get("vnp_OrderInfo");
        if (paymentId == null) {
            response.sendRedirect(frontendUrl + "/order-error?message=Payment information not found");
            return;
        }

        // Lấy và xoá khoá thanh toán trong 1 lệnh (GETDEL): VNPay/trình duyệt gọi lại URL này 2 lần
        // thì lần sau không tìm thấy khoá, nên không tạo 2 đơn cho 1 lần thanh toán.
        String paymentKey = "payment:" + paymentId;
        String paymentStatus = stringRedisTemplate.opsForValue().getAndDelete(paymentKey);
        if (paymentStatus == null) {
            response.sendRedirect(frontendUrl + "/order-error?message=Payment information not found or expired");
            return;
        }

        // TODO(A5): kiểm tra chữ ký vnp_SecureHash và số tiền vnp_Amount trước khi tin kết quả này
        boolean paymentSuccess = vnPayService.handleVNPayResponse(vnp_Params);
        if (!paymentSuccess) {
            response.sendRedirect(frontendUrl + "/order-error?message=Payment failed");
            return;
        }

        try {
            // Kiểm tra kho, tính tiền, trừ kho, tạo đơn: 1 transaction, lỗi thì rollback hết
            orderService.placeOrder(orderRequest, PaymentMethod.VNPAY, transactionReference);
            stringRedisTemplate.delete(orderRequestKey);
            response.sendRedirect(frontendUrl + "/order-success");
        } catch (AppException e) {
            // Khách đã trả tiền nhưng không tạo được đơn (vd. vừa hết hàng): cần hoàn tiền thủ công
            log.error("VNPay đã thanh toán (txnRef={}, ref={}) nhưng không tạo được đơn: {}",
                    paymentId, transactionReference, e.getErrorCode());
            response.sendRedirect(frontendUrl + "/order-error?message="
                    + URLEncoder.encode(e.getErrorCode().getMessage(), StandardCharsets.UTF_8));
        }
    }


    // Create order cod
    @PreAuthorize("#orderRequest.guest != null or @access.isSelf(#orderRequest.userId)")
    @PostMapping("/create_cod")
    public ResponseEntity<TransactionStatusDTO> createOrderByCOD(@Valid @RequestBody PlaceOrderRequest orderRequest) {
        TransactionStatusDTO transactionStatusDTO = new TransactionStatusDTO();
        try {
            Order order = orderService.placeOrder(orderRequest, PaymentMethod.COD, null);
            transactionStatusDTO.setStatus("Ok");
            transactionStatusDTO.setMessage("Create Order successfully processed");
            transactionStatusDTO.setData(order.getOrderCode());
            return ResponseEntity.ok(transactionStatusDTO);
        } catch (AppException e) {
            // Hết hàng, voucher không hợp lệ...: transaction đã rollback, kho không bị trừ
            transactionStatusDTO.setStatus("No");
            transactionStatusDTO.setMessage(e.getErrorCode().getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(transactionStatusDTO);
        }
    }

    // Update order by id
    @PreAuthorize("hasAuthority('order:update')")
    @PutMapping("/update/orId={id}")
    public OrderResponse updateOrder(@PathVariable("id") int orId, @RequestBody OrderRequest orderRequest) {
        return orderService.updateOrder(orId, orderRequest);
    }

    // Update order by id
    @PreAuthorize("hasAuthority('order:refund')")
    @PutMapping("/refund")
    public OrderResponse refundOrder(@RequestBody OrderRefundRequest request) {
        return orderService.refundOrder(request);
    }

    // Cancel order by id
    @PreAuthorize("@access.can('order:cancel', 'order', #id)")
    @PutMapping("/cancel/orId={id}")
    public String cancelOrder(@PathVariable("id") int id, @RequestBody CancelOrderRequest request) {
        return orderService.cancelOrder(id, request);
    }

    // Cancel order by id
    @PreAuthorize("hasAuthority('order:update')")
    @PutMapping("/status")
    public String setStatusOrder(@RequestBody OrderStatusRequest request) {
        return orderService.setStatusOrder(request);
    }

    /**
     * Response to Client
     *
     */

    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping("/list")
    public List<OrderResponse> getOrdersList() {
        return orderService.getOrdersList();
    }

    //search Order by Email
    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping("/search_order/email/")
    public List<OrderResponse> searchOrderEmail(@RequestParam String email) {
        return orderService.getOrdersListEmail(email);
    }

    //search Order by phone number
    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping("/search_order/phone/")
    public List<OrderResponse> searchOrder(@RequestParam String phone) {
        return orderService.getOrdersListPhone(phone);
    }

    //search Order by id
    @PreAuthorize("@access.can('order:read', 'order', #orderId)")
    @GetMapping("/oId={id}")
    public OrderResponse getOrderByID(@PathVariable("id") int orderId) {
        return orderService.getOrderResponse(orderId);
    }

    @PreAuthorize("@access.can('order:read', 'order-code', #code)")
    @GetMapping("/code={code}")
    public OrderResponse getOrderByCode(@PathVariable("code") String code) {
        return orderService.getOrderCodeResponse(code);
    }



}
