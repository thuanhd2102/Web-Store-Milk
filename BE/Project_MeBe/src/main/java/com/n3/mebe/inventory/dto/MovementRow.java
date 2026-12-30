package com.n3.mebe.inventory.dto;

import com.n3.mebe.inventory.entity.StockMovementType;

import java.time.LocalDateTime;

public record MovementRow(long movementId, int productId, String productName, StockMovementType type, int quantity,
                          int balanceAfter, String refCode, String note, String createdBy, LocalDateTime createdAt) {
}
