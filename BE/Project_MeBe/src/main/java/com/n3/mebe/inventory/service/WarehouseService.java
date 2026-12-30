package com.n3.mebe.inventory.service;

import com.n3.mebe.branch.entity.Branch;
import com.n3.mebe.branch.event.BranchCreatedEvent;
import com.n3.mebe.branch.repository.IBranchRepository;
import com.n3.mebe.branch.service.BranchCloseCheck;
import com.n3.mebe.branch.service.BranchScope;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.inventory.dto.WarehouseRequest;
import com.n3.mebe.inventory.dto.WarehouseResponse;
import com.n3.mebe.inventory.entity.StockTransferStatus;
import com.n3.mebe.inventory.entity.Warehouse;
import com.n3.mebe.inventory.repository.IStockLevelRepository;
import com.n3.mebe.inventory.repository.IStockTransferRepository;
import com.n3.mebe.inventory.repository.IWarehouseRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WarehouseService implements BranchCloseCheck {

    private final IWarehouseRepository warehouseRepository;
    private final IStockLevelRepository levelRepository;
    private final IStockTransferRepository transferRepository;
    private final IBranchRepository branchRepository;
    private final IProductRepository productRepository;
    private final WarehouseAccess access;
    private final BranchScope scope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<WarehouseResponse> list() {
        Map<Integer, IStockLevelRepository.Summary> summaries = levelRepository.summarize().stream()
                .collect(Collectors.toMap(IStockLevelRepository.Summary::getWarehouseId, Function.identity()));
        boolean all = scope.isAll();
        Set<Integer> mine = all ? Set.of() : scope.branchIds();
        return warehouseRepository.findAllByOrderByWarehouseIdAsc().stream().map(w -> {
            boolean accessible = all || (w.getBranch() != null && mine.contains(w.getBranch().getBranchId()));
            IStockLevelRepository.Summary s = summaries.get(w.getWarehouseId());
            return toResponse(w, accessible, s == null ? 0 : s.getTotalOnHand(), s == null ? 0 : s.getLowStockCount());
        }).toList();
    }

    @Transactional
    public WarehouseResponse create(WarehouseRequest request) {
        if (warehouseRepository.existsByCode(request.code())) throw new AppException(ErrorCode.WAREHOUSE_CODE_EXIST);
        Warehouse warehouse = new Warehouse();
        apply(warehouse, request);
        warehouse.setCreatedAt(LocalDateTime.now(clock));
        warehouseRepository.save(warehouse);
        return toResponse(warehouse, access.covers(warehouse), 0, 0);
    }

    @Transactional
    public WarehouseResponse update(int warehouseId, WarehouseRequest request) {
        Warehouse warehouse = warehouseRepository.findForUpdate(warehouseId)
                .orElseThrow(() -> new AppException(ErrorCode.WAREHOUSE_NOT_FOUND));
        if (!warehouse.getVersion().equals(request.version())) throw new AppException(ErrorCode.CONCURRENT_MODIFICATION);
        if (!warehouse.getCode().equals(request.code()) && warehouseRepository.existsByCode(request.code())) {
            throw new AppException(ErrorCode.WAREHOUSE_CODE_EXIST);
        }
        if (warehouse.isActive() && !request.active()) requireCanClose(warehouse);
        apply(warehouse, request);
        warehouseRepository.saveAndFlush(warehouse);
        return toResponse(warehouse, access.covers(warehouse), levelRepository.totalOnHand(warehouseId), 0);
    }

    /** Chọn kho cấp hàng cho website: số bán được của mọi sản phẩm đổi theo tồn của kho này. */
    @Transactional
    public void setOnlineSource(int warehouseId) {
        // Khoá ghi kho online cũ trước: đợi các đơn đang trừ kho xong, đơn mới chờ tới khi đổi xong
        Warehouse current = warehouseRepository.findOnlineSourceForUpdate().orElse(null);
        Warehouse next = warehouseRepository.findForUpdate(warehouseId)
                .orElseThrow(() -> new AppException(ErrorCode.WAREHOUSE_NOT_FOUND));
        if (!next.isActive()) throw new AppException(ErrorCode.WAREHOUSE_INACTIVE);
        if (next.isOnlineSource()) return;
        if (current != null) {
            current.setOnlineSource(false);
            warehouseRepository.saveAndFlush(current); // bỏ cờ cũ trước, unique index chỉ cho một kho online
        }
        next.setOnlineSource(true);
        warehouseRepository.saveAndFlush(next);
        levelRepository.copyToProducts(warehouseId);
        productRepository.markAllEmpty(ProductStatus.IN_STOCK, ProductStatus.OUT_OF_STOCK);
        productRepository.markAllRestocked(ProductStatus.OUT_OF_STOCK, ProductStatus.IN_STOCK);
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onBranchCreated(BranchCreatedEvent event) {
        create(new WarehouseRequest("KHO-" + event.code(), shorten("Kho " + event.name()), event.address(),
                event.branchId(), true, null));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireCanClose(int branchId) {
        if (warehouseRepository.existsByBranchBranchIdAndActiveTrue(branchId)) {
            throw new AppException(ErrorCode.BRANCH_HAS_WAREHOUSE);
        }
    }

    private void requireCanClose(Warehouse warehouse) {
        int id = warehouse.getWarehouseId();
        if (warehouse.isOnlineSource()) throw new AppException(ErrorCode.WAREHOUSE_IS_ONLINE);
        if (levelRepository.totalOnHand(id) > 0) throw new AppException(ErrorCode.WAREHOUSE_NOT_EMPTY);
        if (transferRepository.existsOpen(id, List.of(StockTransferStatus.DRAFT, StockTransferStatus.SHIPPED))) {
            throw new AppException(ErrorCode.WAREHOUSE_HAS_TRANSFER);
        }
    }

    private void apply(Warehouse warehouse, WarehouseRequest request) {
        warehouse.setCode(request.code());
        warehouse.setName(request.name().trim());
        warehouse.setAddress(request.address());
        warehouse.setActive(request.active());
        Branch branch = request.branchId() == null ? null : branchRepository.findById(request.branchId())
                .orElseThrow(() -> new AppException(ErrorCode.BRANCH_NOT_FOUND));
        if (branch != null && request.active() && !branch.isActive()) throw new AppException(ErrorCode.BRANCH_INACTIVE);
        warehouse.setBranch(branch);
    }

    private static String shorten(String name) {
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    private static WarehouseResponse toResponse(Warehouse w, boolean accessible, long totalOnHand, long lowStockCount) {
        Branch branch = w.getBranch();
        return new WarehouseResponse(w.getWarehouseId(), w.getCode(), w.getName(), w.getAddress(),
                branch != null ? branch.getBranchId() : null, branch != null ? branch.getName() : null,
                w.isOnlineSource(), w.isActive(), w.getVersion(), accessible,
                accessible ? totalOnHand : null, accessible ? lowStockCount : null);
    }
}
