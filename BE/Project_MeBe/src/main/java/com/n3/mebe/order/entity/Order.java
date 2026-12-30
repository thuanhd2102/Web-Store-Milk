package com.n3.mebe.order.entity;

import java.math.BigDecimal;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;
import com.n3.mebe.voucher.entity.Voucher;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Table(name = "[order]")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    int orderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    User user;

    @Column(name = "first_name")
    String firstName;

    @Column(name = "last_name")
    String lastName;

    String email;

    @Column(name = "phone")
    String phoneNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voucher_id")
    Voucher voucher;

    @Column(name = "order_code")
    String orderCode;

    @Column(name = "shipping_address")
    String shipAddress;

    @Column(name = "[status]")
    @Convert(converter = OrderStatus.JpaConverter.class)
    OrderStatus status;

    @Column(name = "total_amount")
    BigDecimal totalAmount;

    /** Tiền hàng lúc mua. totalAmount = subtotal - discountAmount + shippingFee. Null: đơn cũ không rõ số. */
    BigDecimal subtotal;

    @Column(name = "discount_amount")
    BigDecimal discountAmount;

    @Column(name = "shipping_fee")
    BigDecimal shippingFee;

    /** Mã voucher lúc mua, giữ nguyên dù voucher bị sửa. */
    @Column(name = "voucher_code")
    String voucherCode;

    @Column(name = "order_type")
    @Convert(converter = PaymentMethod.JpaConverter.class)
    PaymentMethod orderType;

    @Column(name = "payment_status")
    @Convert(converter = PaymentStatus.JpaConverter.class)
    PaymentStatus paymentStatus;

    String note;

    @Column(name = "created_at")
    Instant createdAt;

    @Column(name = "updated_at")
    Instant updatedAt;

    // Optimistic locking: 2 người cùng đổi trạng thái 1 đơn -> 1 bên nhận 409
    @Version
    @Column(name = "[version]")
    Long version;

    /** Hash của Idempotency-Key client gửi lúc đặt hàng. Unique trong DB (V6); null nếu client không gửi. */
    @Column(name = "idempotency_key")
    String idempotencyKey;

    @Column(name = "idempotency_fingerprint")
    String idempotencyFingerprint;

    /** Kho đã xuất hàng cho đơn; huỷ đơn thì trả về kho này. */
    @Column(name = "warehouse_id")
    Integer warehouseId;

    @OneToMany(mappedBy = "order" , cascade = CascadeType.ALL)
    List<OrderDetail> orderDetails;
}
