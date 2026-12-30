package com.n3.mebe.order.dto.response;

import java.math.BigDecimal;
import com.n3.mebe.order.entity.OrderStatus;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;


import com.n3.mebe.user.entity.User;
import com.n3.mebe.voucher.dto.response.VoucherResponse;
import jakarta.persistence.Column;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
public class OrderResponse {

    private int orderId;
    private OrderUserResponse user;

    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;

    private VoucherResponse voucher;
    private String orderCode;
    private String shipAddress;
    private OrderStatus status;
    /** Null với đơn cũ không rõ số. */
    private BigDecimal subtotal;

    private BigDecimal discountAmount;

    private BigDecimal shippingFee;

    private BigDecimal totalAmount;

    /** Mã voucher lúc mua. */
    private String voucherCode;
    private PaymentMethod orderType;
    private PaymentStatus paymentStatus;
    private String note;
    private Instant createdAt;
    private Instant updatedAt;
    
}
