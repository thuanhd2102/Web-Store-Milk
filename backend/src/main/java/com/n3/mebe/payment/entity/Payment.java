package com.n3.mebe.payment.entity;

import com.n3.mebe.payment.api.PaymentStatus;
import com.n3.mebe.payment.api.PaymentMethod;
import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;


import java.time.Instant;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private int paymentId;

    /** Chỉ giữ id: thanh toán không cần biết đơn hàng gồm những gì. */
    @Column(name = "order_id")
    private int orderId;

    private BigDecimal amount;

    @Column(name = "payment_type")
    @Convert(converter = PaymentMethod.JpaConverter.class)
    private PaymentMethod paymentType;

    @Column(name = "payment_status")
    @Convert(converter = PaymentStatus.JpaConverter.class)
    private PaymentStatus paymentStatus;

    @Column(name = "transaction_reference")
    private String transactionReference;

    /** Mã gửi sang cổng thanh toán (vnp_TxnRef). Unique trong DB (V5); null với COD và đơn cũ. */
    @Column(name = "gateway_txn_ref")
    private String gatewayTxnRef;

    @Column(name = "created_at")
    private Instant createAt;

    @Column(name = "updated_at")
    private Instant updateAt;


}
