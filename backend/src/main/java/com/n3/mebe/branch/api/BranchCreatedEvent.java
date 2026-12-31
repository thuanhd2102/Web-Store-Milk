package com.n3.mebe.branch.api;

/** Phát trong cùng transaction tạo cửa hàng: module inventory tạo kho cho cửa hàng đó. */
public record BranchCreatedEvent(int branchId, String code, String name, String address) {
}
