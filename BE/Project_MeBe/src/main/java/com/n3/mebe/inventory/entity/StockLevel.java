package com.n3.mebe.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/** Tồn của một sản phẩm trong một kho. Chỉ StockService được đổi {@code onHand}. */
@Entity
@Table(name = "stock_level")
@Getter
@Setter
@NoArgsConstructor
public class StockLevel {

    @EmbeddedId
    private Key id;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    /** Tồn từ mức này trở xuống thì báo sắp hết; 0 là không báo. */
    @Column(name = "min_stock", nullable = false)
    private int minStock;

    public StockLevel(int warehouseId, int productId, int onHand) {
        this.id = new Key(warehouseId, productId);
        this.onHand = onHand;
    }

    @Embeddable
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {

        @Column(name = "warehouse_id")
        private Integer warehouseId;

        @Column(name = "product_id")
        private Integer productId;
    }
}
