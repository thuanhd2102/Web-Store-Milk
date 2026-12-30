package com.n3.mebe.inventory.repository;

import com.n3.mebe.inventory.entity.StockTransfer;
import com.n3.mebe.inventory.entity.StockTransferStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface IStockTransferRepository extends JpaRepository<StockTransfer, Integer> {

    @EntityGraph(attributePaths = {"from", "to"})
    @Query("SELECT t FROM StockTransfer t WHERE (:status IS NULL OR t.status = :status) "
            + "AND (:all = true OR t.from.branch.branchId IN :branchIds OR t.to.branch.branchId IN :branchIds) "
            + "ORDER BY t.transferId DESC")
    Page<StockTransfer> search(@Param("status") StockTransferStatus status, @Param("all") boolean all,
                               @Param("branchIds") Collection<Integer> branchIds, Pageable pageable);

    @Query("SELECT COUNT(t) > 0 FROM StockTransfer t WHERE t.status IN :statuses "
            + "AND (t.from.warehouseId = :warehouseId OR t.to.warehouseId = :warehouseId)")
    boolean existsOpen(@Param("warehouseId") int warehouseId, @Param("statuses") Collection<StockTransferStatus> statuses);
}
