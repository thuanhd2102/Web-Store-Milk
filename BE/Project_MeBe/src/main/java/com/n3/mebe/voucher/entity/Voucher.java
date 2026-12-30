package com.n3.mebe.voucher.entity;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "voucher")
public class Voucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "voucher_id")
    private int voucherId;

    @Column(name = "voucher_code")
    private String voucherCode;

    @Column(name = "discount_type")
    private String discountType;

    @Column(name = "discount_value")
    private int discountValue;

    @Column(name = "[name]")
    private String name;

    @Column(name = "cost")
    private BigDecimal cost;

    private float quantity;

    @Column(name = "minimum_apply")
    private BigDecimal minimumApply;

    @Column(name = "max_discount")
    private BigDecimal maxDiscount;


    @Column(name = "is_active")
    private boolean isActive;

    @Column(name = "is_public")
    private boolean isPublic;

    @Column(name = "date_start")
    private Instant startDate;

    @Column(name = "date_end")
    private Instant endDate;

    @Column(name = "create_at")
    private Instant createAt;

    @Column(name = "update_at")
    private Instant updateAt;

}
