package com.n3.mebe.inventory.repository;

import com.n3.mebe.inventory.dto.StockRow;
import com.n3.mebe.inventory.entity.StockLevel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IStockLevelRepository extends JpaRepository<StockLevel, StockLevel.Key> {

    /** Cộng/trừ tồn nguyên tử, không bao giờ xuống dưới 0. Trả về 0 nếu không đủ hàng hoặc chưa có dòng tồn. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE StockLevel l SET l.onHand = l.onHand + :delta "
            + "WHERE l.id.warehouseId = :warehouseId AND l.id.productId = :productId AND l.onHand + :delta >= 0")
    int change(@Param("warehouseId") int warehouseId, @Param("productId") int productId, @Param("delta") int delta);

    @Query("SELECT l.onHand FROM StockLevel l WHERE l.id.warehouseId = :warehouseId AND l.id.productId = :productId")
    Optional<Integer> findOnHand(@Param("warehouseId") int warehouseId, @Param("productId") int productId);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE StockLevel l SET l.minStock = :minStock "
            + "WHERE l.id.warehouseId = :warehouseId AND l.id.productId = :productId")
    int setMinStock(@Param("warehouseId") int warehouseId, @Param("productId") int productId, @Param("minStock") int minStock);

    @Query("SELECT COALESCE(SUM(l.onHand), 0) FROM StockLevel l WHERE l.id.warehouseId = :warehouseId")
    long totalOnHand(@Param("warehouseId") int warehouseId);

    /** Đổi kho online: số bán được trên web lấy lại theo tồn của kho mới. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = COALESCE((SELECT l.onHand FROM StockLevel l "
            + "WHERE l.id.warehouseId = :warehouseId AND l.id.productId = p.productId), 0), p.version = p.version + 1")
    void copyToProducts(@Param("warehouseId") int warehouseId);

    @Query("SELECT l.id.warehouseId AS warehouseId, SUM(l.onHand) AS totalOnHand, "
            + "SUM(CASE WHEN l.minStock > 0 AND l.onHand <= l.minStock THEN 1 ELSE 0 END) AS lowStockCount "
            + "FROM StockLevel l GROUP BY l.id.warehouseId")
    List<Summary> summarize();

    /** Mọi sản phẩm với tồn ở một kho; sản phẩm chưa từng có trong kho thì tồn 0. */
    @Query("SELECT new com.n3.mebe.inventory.dto.StockRow(p.productId, p.name, p.images, p.status, "
            + "COALESCE(l.onHand, 0), COALESCE(l.minStock, 0)) "
            + "FROM Product p LEFT JOIN StockLevel l ON l.id.productId = p.productId AND l.id.warehouseId = :warehouseId "
            + "WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')) "
            + "AND (:low = false OR (l.minStock > 0 AND l.onHand <= l.minStock)) "
            + "AND (:out = false OR COALESCE(l.onHand, 0) = 0) ORDER BY p.name, p.productId")
    Page<StockRow> search(@Param("warehouseId") int warehouseId, @Param("q") String q, @Param("low") boolean low,
                          @Param("out") boolean out, Pageable pageable);

    interface Summary {
        Integer getWarehouseId();

        Long getTotalOnHand();

        Long getLowStockCount();
    }
}
