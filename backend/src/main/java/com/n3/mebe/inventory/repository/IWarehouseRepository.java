package com.n3.mebe.inventory.repository;

import com.n3.mebe.inventory.entity.Warehouse;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface IWarehouseRepository extends JpaRepository<Warehouse, Integer> {

    boolean existsByCode(String code);

    boolean existsByBranchBranchIdAndActiveTrue(int branchId);

    @EntityGraph(attributePaths = "branch")
    List<Warehouse> findAllByOrderByWarehouseIdAsc();

    /**
     * Kho cấp hàng cho website, khoá đọc tới hết transaction: nhiều đơn vẫn chạy song song,
     * nhưng đổi kho online phải chờ các đơn đang trừ kho xong.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT w FROM Warehouse w WHERE w.onlineSource = true")
    Optional<Warehouse> findOnlineSource();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Warehouse w WHERE w.onlineSource = true")
    Optional<Warehouse> findOnlineSourceForUpdate();

    /** Khoá đọc: không ai ngừng được kho trong lúc đang ghi sổ. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT w FROM Warehouse w WHERE w.warehouseId = :id")
    Optional<Warehouse> findForStockChange(@Param("id") int warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Warehouse w WHERE w.warehouseId = :id")
    Optional<Warehouse> findForUpdate(@Param("id") int warehouseId);
}
