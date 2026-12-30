package com.n3.mebe.inventory.dto;

/**
 * {@code accessible = false}: chỉ biết tên để chọn làm nơi chuyển hàng, không xem được tồn
 * (các số tổng là null).
 */
public record WarehouseResponse(int warehouseId, String code, String name, String address, Integer branchId,
                                String branchName, boolean onlineSource, boolean active, Long version,
                                boolean accessible, Long totalOnHand, Long lowStockCount) {
}
