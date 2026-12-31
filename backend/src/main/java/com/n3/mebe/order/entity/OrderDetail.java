package com.n3.mebe.order.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "order_detail")
public class OrderDetail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_detail_id")
    private int odId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    /** Chỉ giữ id, để dẫn link và trả hàng về kho. Khoá ngoại trong DB vẫn bảo đảm sản phẩm có thật. */
    @Column(name = "product_id")
    private int productId;

    /** Tên và ảnh LÚC MUA. Admin sửa sản phẩm về sau thì đơn cũ không đổi. */
    @Column(name = "product_name", nullable = false)
    private String productName;

    @Column(name = "product_image")
    private String productImage;

    private int quantity;

    private BigDecimal price;

    @Column(name = "sale_price")
    private BigDecimal salePrice;

}
