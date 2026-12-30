package com.n3.mebe.inventory.service;

import java.util.Map;

/** Nơi duy nhất thay đổi tồn kho. Website, quầy, phiếu kho đều gọi vào đây. */
public interface IStockService {

    /**
     * Trừ kho online cho một đơn, trong transaction của người gọi. Thiếu món nào thì ném
     * AppException(PRODUCT_QUANTITY_END) và cả đơn rollback. Trả về id kho đã trừ để lưu vào đơn.
     */
    int sellOnline(Map<Integer, Integer> quantityByProductId, String orderCode);

    /** Trả hàng của đơn bị huỷ về đúng kho đã xuất. */
    void returnSale(Integer warehouseId, Map<Integer, Integer> quantityByProductId, String orderCode);

    /** Tồn đầu của sản phẩm mới tạo, vào kho online. */
    void openStock(int productId, int quantity);
}
