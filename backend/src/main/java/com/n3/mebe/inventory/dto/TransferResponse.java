package com.n3.mebe.inventory.dto;

import com.n3.mebe.inventory.entity.StockTransferStatus;

import java.time.LocalDateTime;
import java.util.List;

/** {@code canShip}, {@code canReceive}, {@code canCancel}: người đang xem làm được gì với phiếu lúc này. */
public record TransferResponse(int transferId, String code, int fromWarehouseId, String fromName, int toWarehouseId,
                               String toName, StockTransferStatus status, String note, String receiveNote,
                               LocalDateTime createdAt, LocalDateTime shippedAt, LocalDateTime finishedAt,
                               List<Line> lines, boolean canShip, boolean canReceive, boolean canCancel) {

    public record Line(int productId, String productName, int quantity, Integer receivedQuantity) {
    }
}
