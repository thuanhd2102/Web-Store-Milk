package com.n3.mebe.inventory.service;

import com.n3.mebe.branch.service.BranchScope;
import com.n3.mebe.inventory.entity.Warehouse;
import com.n3.mebe.inventory.repository.IWarehouseRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Tải kho và kiểm tra người đang đăng nhập có được làm việc với kho đó không. */
@Component
@RequiredArgsConstructor
public class WarehouseAccess {

    private final IWarehouseRepository warehouseRepository;
    private final BranchScope scope;

    public Warehouse require(int warehouseId) {
        Warehouse warehouse = find(warehouseId);
        if (!covers(warehouse)) throw new AppException(ErrorCode.WAREHOUSE_FORBIDDEN);
        return warehouse;
    }

    public Warehouse find(int warehouseId) {
        return warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new AppException(ErrorCode.WAREHOUSE_NOT_FOUND));
    }

    public boolean covers(Warehouse warehouse) {
        return scope.covers(warehouse.getBranch() != null ? warehouse.getBranch().getBranchId() : null);
    }
}
