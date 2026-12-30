package com.n3.mebe.order.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.shared.dto.TransactionStatusDTO;
import com.n3.mebe.order.dto.request.CancelOrderRequest;
import com.n3.mebe.order.dto.request.OrderRefundRequest;
import com.n3.mebe.order.dto.request.OrderStatusRequest;
import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.dto.request.UpdateOrderRequest;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.service.IOrderQueryService;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.shared.web.RateLimit;
import com.n3.mebe.order.service.impl.CodCheckoutService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService;
import com.n3.mebe.shared.exception.AppException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class OrderController {

    private final IOrderService orderService;

    private final IOrderQueryService orderQueryService;

    private final CodCheckoutService codCheckoutService;

    private final VNPayCheckoutService vnPayCheckoutService;

    // Không để final: lombok.copyableAnnotations không phải lúc nào cũng chép @Value sang constructor
    // (vd. đường dẫn project có dấu cách trên Windows) -> app không khởi động được
    @Value("${app.frontend-url}")
    private String frontendUrl;

    /**
     * Request from Client
     *
     */





    // VNPay chuyển trình duyệt của khách về đây sau khi thanh toán. Công khai (không có JWT), tin cậy nhờ chữ ký VNPay.
    @GetMapping("/order/create_vnpay")
    public void createOrderByVNPay(
            @RequestParam Map<String, String> vnp_Params,
            HttpServletResponse response) throws IOException {

        VNPayCheckoutService.Result result;
        try {
            result = vnPayCheckoutService.confirm(vnp_Params);
        } catch (RuntimeException e) {
            // Trình duyệt đang chờ ở đây nên luôn phải chuyển về FE; IPN sẽ thử tạo đơn lại
            log.error("Không xử lý được kết quả VNPay (txnRef={})", vnp_Params.get("vnp_TxnRef"), e);
            redirectToError(response, "Payment is being processed");
            return;
        }
        switch (result.status()) {
            case CONFIRMED, ALREADY_CONFIRMED -> response.sendRedirect(frontendUrl + "/order-success");
            default -> redirectToError(response, result.message());
        }
    }

    private void redirectToError(HttpServletResponse response, String message) throws IOException {
        response.sendRedirect(frontendUrl + "/order-error?message=" + URLEncoder.encode(message, StandardCharsets.UTF_8));
    }


    // Create order cod
    @PreAuthorize("#orderRequest.guest != null or @access.isSelf(#orderRequest.userId)")
    @RateLimit(name = "checkout", max = 20)
    @PostMapping({"/api/v1/orders", "/order/create_cod"})
    public ResponseEntity<TransactionStatusDTO> createOrderByCOD(
            @Valid @RequestBody PlaceOrderRequest orderRequest,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
        TransactionStatusDTO transactionStatusDTO = new TransactionStatusDTO();
        try {
            Order order = codCheckoutService.place(orderRequest, idempotencyKey);
            transactionStatusDTO.setStatus("Ok");
            transactionStatusDTO.setMessage("Create Order successfully processed");
            transactionStatusDTO.setData(order.getOrderCode());
            return ResponseEntity.ok(transactionStatusDTO);
        } catch (AppException e) {
            // Hết hàng, voucher không hợp lệ...: transaction đã rollback, kho không bị trừ
            transactionStatusDTO.setStatus("No");
            transactionStatusDTO.setMessage(e.getErrorCode().getMessage());
            return ResponseEntity.status(e.getErrorCode().getHttpStatus()).body(transactionStatusDTO);
        }
    }

    // Update order by id
    @PreAuthorize("hasAuthority('order:update')")
    @PutMapping({"/api/v1/orders/{id}", "/order/update/orId={id}"})
    public OrderResponse updateOrder(@PathVariable("id") int orId, @Valid @RequestBody UpdateOrderRequest request) {
        return orderService.updateOrder(orId, request);
    }

    // Update order by id
    @PreAuthorize("hasAuthority('order:refund')")
    @PutMapping({"/api/v1/orders/refund", "/order/refund"})
    public OrderResponse refundOrder(@Valid @RequestBody OrderRefundRequest request) {
        return orderService.refundOrder(request);
    }

    // Cancel order by id
    @PreAuthorize("@access.can('order:cancel', 'order', #id)")
    @PutMapping({"/api/v1/orders/{id}/cancel", "/order/cancel/orId={id}"})
    public String cancelOrder(@PathVariable("id") int id, @Valid @RequestBody CancelOrderRequest request) {
        return orderService.cancelOrder(id, request);
    }

    // Cancel order by id
    @PreAuthorize("hasAuthority('order:update')")
    @PutMapping({"/api/v1/orders/status", "/order/status"})
    public String setStatusOrder(@Valid @RequestBody OrderStatusRequest request) {
        return orderService.setStatusOrder(request);
    }

    /**
     * Response to Client
     *
     */

    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping({"/api/v1/orders/all", "/order/list"})
    public List<OrderResponse> getOrdersList() {
        return orderQueryService.getOrdersList();
    }

    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping({"/api/v1/orders", "/order/page"})
    public PageResponse<OrderResponse> getOrdersPage(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return orderQueryService.getOrdersPage(page, size);
    }

    //search Order by Email
    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping({"/api/v1/orders/search/email", "/order/search_order/email/"})
    public List<OrderResponse> searchOrderEmail(@RequestParam String email) {
        return orderQueryService.getOrdersListEmail(email);
    }

    //search Order by phone number
    @PreAuthorize("hasAuthority('order:read:all')")
    @GetMapping({"/api/v1/orders/search/phone", "/order/search_order/phone/"})
    public List<OrderResponse> searchOrder(@RequestParam String phone) {
        return orderQueryService.getOrdersListPhone(phone);
    }

    //search Order by id
    @PreAuthorize("@access.can('order:read', 'order', #orderId)")
    @GetMapping({"/api/v1/orders/{id}", "/order/oId={id}"})
    public OrderResponse getOrderByID(@PathVariable("id") int orderId) {
        return orderQueryService.getOrderResponse(orderId);
    }

    @PreAuthorize("@access.can('order:read', 'order-code', #code)")
    @GetMapping({"/api/v1/orders/code/{code}", "/order/code={code}"})
    public OrderResponse getOrderByCode(@PathVariable("code") String code) {
        return orderQueryService.getOrderCodeResponse(code);
    }



}
