package com.n3.mebe.inventory.service.impl;

import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.event.ProductCreatedEvent;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.inventory.entity.StockMovementType;
import com.n3.mebe.inventory.service.IStockService;
import com.n3.mebe.inventory.service.StockLedger;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class StockService implements IStockService {

    private final StockLedger ledger;
    private final IProductRepository productRepository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public int sellOnline(Map<Integer, Integer> quantityByProductId, String orderCode) {
        int warehouseId = ledger.onlineWarehouse().getWarehouseId();
        for (Map.Entry<Integer, Integer> item : new TreeMap<>(quantityByProductId).entrySet()) {
            if (productRepository.reserveStock(item.getKey(), item.getValue()) == 0) {
                throw new AppException(ErrorCode.PRODUCT_QUANTITY_END);
            }
            ledger.record(warehouseId, item.getKey(), -item.getValue(), StockMovementType.SALE, orderCode, null,
                    ErrorCode.PRODUCT_QUANTITY_END);
        }
        productRepository.markStatusWhenEmpty(quantityByProductId.keySet(), ProductStatus.OUT_OF_STOCK);
        return warehouseId;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void returnSale(Integer warehouseId, Map<Integer, Integer> quantityByProductId, String orderCode) {
        int onlineId = ledger.onlineWarehouse().getWarehouseId();
        int targetId = warehouseId != null ? warehouseId : onlineId;
        for (Map.Entry<Integer, Integer> item : new TreeMap<>(quantityByProductId).entrySet()) {
            if (targetId == onlineId) {
                productRepository.releaseStock(item.getKey(), item.getValue());
            } else {
                // Kho online đã đổi sau khi đơn này được đặt: hàng về kho cũ, web không có thêm hàng
                productRepository.reduceTotalSold(item.getKey(), item.getValue());
            }
            ledger.record(targetId, item.getKey(), item.getValue(), StockMovementType.SALE_RETURN, orderCode, null,
                    ErrorCode.STOCK_NOT_ENOUGH);
        }
        if (targetId == onlineId && !quantityByProductId.isEmpty()) {
            productRepository.markStatusWhenRestocked(quantityByProductId.keySet(), ProductStatus.OUT_OF_STOCK, ProductStatus.IN_STOCK);
        }
    }

    /** Tồn đầu của sản phẩm mới tạo, vào kho online. Lỗi ở đây thì sản phẩm cũng không được tạo. */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onProductCreated(ProductCreatedEvent event) {
        ledger.post(ledger.onlineWarehouse().getWarehouseId(),
                Map.of(event.productId(), event.openingQuantity()), StockMovementType.OPENING,
                null, "Tồn khi tạo sản phẩm");
    }
}
