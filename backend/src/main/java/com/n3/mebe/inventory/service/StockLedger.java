package com.n3.mebe.inventory.service;

import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.inventory.entity.StockLevel;
import com.n3.mebe.inventory.entity.StockMovement;
import com.n3.mebe.inventory.entity.StockMovementType;
import com.n3.mebe.inventory.entity.Warehouse;
import com.n3.mebe.inventory.event.ProductBackInStockEvent;
import com.n3.mebe.inventory.repository.IStockLevelRepository;
import com.n3.mebe.inventory.repository.IStockMovementRepository;
import com.n3.mebe.inventory.repository.IWarehouseRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lõi sổ kho: mỗi thay đổi tồn = một UPDATE nguyên tử trên stock_level + một dòng stock_movement.
 * Kho online thì {@code product.quantity} đổi theo trong cùng transaction.
 *
 * <p>Thứ tự khoá luôn là: kho online → kho đang ghi → product → stock_level, và productId tăng dần,
 * nên hai thao tác cùng lúc không khoá chéo nhau.
 */
@Component
@RequiredArgsConstructor
public class StockLedger {

    private final IWarehouseRepository warehouseRepository;
    private final IStockLevelRepository levelRepository;
    private final IStockMovementRepository movementRepository;
    private final IProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Kho online hiện tại, giữ khoá đọc tới hết transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Warehouse onlineWarehouse() {
        return warehouseRepository.findOnlineSource()
                .orElseThrow(() -> new AppException(ErrorCode.WAREHOUSE_NOT_FOUND));
    }

    /**
     * Ghi thay đổi cho nhiều sản phẩm của một kho (phiếu nhập, xuất, kiểm kê, chuyển kho).
     * Số âm mà không đủ hàng thì ném STOCK_NOT_ENOUGH, cả phiếu rollback.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void post(int warehouseId, Map<Integer, Integer> deltas, StockMovementType type, String refCode, String note) {
        boolean online = onlineWarehouse().getWarehouseId() == warehouseId;
        Warehouse warehouse = warehouseRepository.findForStockChange(warehouseId)
                .orElseThrow(() -> new AppException(ErrorCode.WAREHOUSE_NOT_FOUND));
        if (!warehouse.isActive()) throw new AppException(ErrorCode.WAREHOUSE_INACTIVE);

        TreeMap<Integer, Integer> changes = new TreeMap<>(deltas);
        changes.values().removeIf(d -> d == 0);
        if (changes.isEmpty()) return;
        if (productRepository.countByProductIdIn(changes.keySet()) != changes.size()) {
            throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
        }
        for (Map.Entry<Integer, Integer> change : changes.entrySet()) {
            int productId = change.getKey();
            int delta = change.getValue();
            if (online && productRepository.changeQuantity(productId, delta) == 0) {
                throw new AppException(ErrorCode.STOCK_NOT_ENOUGH);
            }
            int balance = record(warehouseId, productId, delta, type, refCode, note, ErrorCode.STOCK_NOT_ENOUGH);
            if (online && delta > 0 && balance == delta) {
                eventPublisher.publishEvent(new ProductBackInStockEvent(productId));
            }
        }
        if (online) {
            productRepository.markStatusWhenEmpty(changes.keySet(), ProductStatus.OUT_OF_STOCK);
            productRepository.markStatusWhenRestocked(changes.keySet(), ProductStatus.OUT_OF_STOCK, ProductStatus.IN_STOCK);
        }
    }

    /** Đổi tồn của kho và ghi sổ; người gọi tự lo {@code product.quantity}. Trả về tồn sau khi đổi. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int record(int warehouseId, int productId, int delta, StockMovementType type, String refCode, String note,
                      ErrorCode whenNotEnough) {
        if (levelRepository.change(warehouseId, productId, delta) == 0) {
            if (delta < 0 || levelRepository.findOnHand(warehouseId, productId).isPresent()) {
                throw new AppException(whenNotEnough);
            }
            insertLevel(warehouseId, productId, delta);
        }
        int balance = levelRepository.findOnHand(warehouseId, productId).orElseThrow();

        StockMovement movement = new StockMovement();
        movement.setWarehouseId(warehouseId);
        movement.setProductId(productId);
        movement.setType(type);
        movement.setQuantity(delta);
        movement.setBalanceAfter(balance);
        movement.setRefCode(refCode);
        movement.setNote(note);
        movement.setCreatedBy(CurrentUser.id().orElse(null));
        movement.setCreatedAt(LocalDateTime.now(clock));
        movementRepository.save(movement);
        return balance;
    }

    /** Sản phẩm lần đầu vào kho này. Hai người cùng nhập lần đầu thì một người nhận 409 và thử lại. */
    void insertLevel(int warehouseId, int productId, int onHand) {
        try {
            levelRepository.saveAndFlush(new StockLevel(warehouseId, productId, onHand));
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.CONCURRENT_MODIFICATION);
        }
    }
}
