package com.n3.mebe.inventory.repository;

import com.n3.mebe.inventory.dto.MovementRow;
import com.n3.mebe.inventory.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IStockMovementRepository extends JpaRepository<StockMovement, Long> {

    @Query("SELECT new com.n3.mebe.inventory.dto.MovementRow(m.movementId, m.productId, p.name, m.type, m.quantity, "
            + "m.balanceAfter, m.refCode, m.note, u.username, m.createdAt) "
            + "FROM StockMovement m JOIN Product p ON p.productId = m.productId LEFT JOIN User u ON u.userId = m.createdBy "
            + "WHERE m.warehouseId = :warehouseId AND (:productId IS NULL OR m.productId = :productId) "
            + "ORDER BY m.movementId DESC")
    Page<MovementRow> search(@Param("warehouseId") int warehouseId, @Param("productId") Integer productId, Pageable pageable);
}
