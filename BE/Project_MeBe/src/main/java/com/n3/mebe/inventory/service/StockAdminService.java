package com.n3.mebe.inventory.service;

import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.inventory.dto.AdjustmentResponse;
import com.n3.mebe.inventory.dto.MinStockRequest;
import com.n3.mebe.inventory.dto.MovementRow;
import com.n3.mebe.inventory.dto.StockAdjustmentRequest;
import com.n3.mebe.inventory.dto.StockFilter;
import com.n3.mebe.inventory.dto.StockRow;
import com.n3.mebe.inventory.entity.StockMovementType;
import com.n3.mebe.inventory.repository.IStockLevelRepository;
import com.n3.mebe.inventory.repository.IStockMovementRepository;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.util.DataUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.TreeMap;

/** Màn hình kho: xem tồn, xem sổ, nhập/xuất huỷ/kiểm kê, đặt mức tối thiểu. */
@Service
@RequiredArgsConstructor
public class StockAdminService {

    static final int MAX_PAGE_SIZE = 100;

    private final StockLedger ledger;
    private final WarehouseAccess access;
    private final IStockLevelRepository levelRepository;
    private final IStockMovementRepository movementRepository;
    private final IProductRepository productRepository;

    @Transactional(readOnly = true)
    public PageResponse<StockRow> search(int warehouseId, String q, StockFilter filter, int page, int size) {
        access.require(warehouseId);
        return PageResponse.of(levelRepository.search(warehouseId, q == null ? "" : q.trim(),
                filter == StockFilter.LOW, filter == StockFilter.OUT, pageable(page, size)));
    }

    @Transactional(readOnly = true)
    public PageResponse<MovementRow> movements(int warehouseId, Integer productId, int page, int size) {
        access.require(warehouseId);
        return PageResponse.of(movementRepository.search(warehouseId, productId, pageable(page, size)));
    }

    /** Ghi một phiếu. Mọi dòng thành công hoặc không dòng nào. */
    @Transactional
    public AdjustmentResponse adjust(StockAdjustmentRequest request) {
        access.require(request.warehouseId());
        Map<Integer, Integer> deltas = new TreeMap<>();
        for (StockAdjustmentRequest.Line line : request.lines()) {
            int delta = switch (request.type()) {
                case RECEIPT -> requirePositive(line.quantity());
                case DISPOSAL -> -requirePositive(line.quantity());
                case COUNT -> {
                    if (line.expected() == null) throw new AppException(ErrorCode.INVALID_REQUEST);
                    yield line.quantity() - line.expected();
                }
            };
            if (deltas.put(line.productId(), delta) != null) throw new AppException(ErrorCode.STOCK_DUPLICATE_PRODUCT);
        }
        StockMovementType type = switch (request.type()) {
            case RECEIPT -> StockMovementType.RECEIPT;
            case DISPOSAL -> StockMovementType.DISPOSAL;
            case COUNT -> StockMovementType.COUNT;
        };
        String prefix = switch (request.type()) {
            case RECEIPT -> "PN";
            case DISPOSAL -> "XH";
            case COUNT -> "KK";
        };
        String refCode = prefix + "-" + DataUtils.generateCode(8);
        ledger.post(request.warehouseId(), deltas, type, refCode, request.reason().trim());
        return new AdjustmentResponse(refCode);
    }

    @Transactional
    public void setMinStock(MinStockRequest request) {
        access.require(request.warehouseId());
        if (!productRepository.existsById(request.productId())) throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
        if (levelRepository.setMinStock(request.warehouseId(), request.productId(), request.minStock()) == 0) {
            ledger.insertLevel(request.warehouseId(), request.productId(), 0);
            levelRepository.setMinStock(request.warehouseId(), request.productId(), request.minStock());
        }
    }

    private static int requirePositive(int quantity) {
        if (quantity < 1) throw new AppException(ErrorCode.STOCK_QUANTITY_INVALID);
        return quantity;
    }

    static PageRequest pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }
}
