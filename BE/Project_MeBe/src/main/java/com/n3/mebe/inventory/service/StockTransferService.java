package com.n3.mebe.inventory.service;

import com.n3.mebe.branch.service.BranchScope;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.inventory.InventoryPermissions;
import com.n3.mebe.inventory.dto.ReceiveTransferRequest;
import com.n3.mebe.inventory.dto.TransferRequest;
import com.n3.mebe.inventory.dto.TransferResponse;
import com.n3.mebe.inventory.entity.StockMovementType;
import com.n3.mebe.inventory.entity.StockTransfer;
import com.n3.mebe.inventory.entity.StockTransferLine;
import com.n3.mebe.inventory.entity.StockTransferStatus;
import com.n3.mebe.inventory.entity.Warehouse;
import com.n3.mebe.inventory.repository.IStockTransferRepository;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.shared.dto.Paging;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.security.CurrentUser;
import com.n3.mebe.shared.util.DataUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chuyển kho: tạo phiếu (chưa đổi tồn) → xuất (trừ kho đi) → nhận (cộng kho đến).
 * Người của kho đi được xuất và huỷ, người của kho đến được nhận.
 */
@Service
@RequiredArgsConstructor
public class StockTransferService {

    private final IStockTransferRepository transferRepository;
    private final IProductRepository productRepository;
    private final StockLedger ledger;
    private final WarehouseAccess access;
    private final BranchScope scope;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<TransferResponse> search(StockTransferStatus status, int page, int size) {
        boolean all = scope.isAll();
        Set<Integer> branchIds = all ? Set.of() : scope.branchIds();
        return PageResponse.of(transferRepository.search(status, all, branchIds.isEmpty() ? Set.of(-1) : branchIds,
                Paging.of(page, size)).map(this::toResponse));
    }

    @Transactional
    public TransferResponse create(TransferRequest request) {
        if (request.fromWarehouseId().equals(request.toWarehouseId())) {
            throw new AppException(ErrorCode.TRANSFER_SAME_WAREHOUSE);
        }
        Warehouse from = access.require(request.fromWarehouseId());
        Warehouse to = access.find(request.toWarehouseId());
        if (!from.isActive() || !to.isActive()) throw new AppException(ErrorCode.WAREHOUSE_INACTIVE);

        Map<Integer, Product> products = productRepository.findAllById(
                        request.lines().stream().map(TransferRequest.Line::productId).toList()).stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));
        StockTransfer transfer = new StockTransfer();
        transfer.setCode("CK-" + DataUtils.generateCode(8));
        transfer.setFrom(from);
        transfer.setTo(to);
        transfer.setStatus(StockTransferStatus.DRAFT);
        transfer.setNote(request.note());
        transfer.setCreatedBy(CurrentUser.id().orElse(null));
        transfer.setCreatedAt(LocalDateTime.now(clock));
        Set<Integer> seen = new TreeSet<>();
        for (TransferRequest.Line requested : request.lines()) {
            if (!seen.add(requested.productId())) throw new AppException(ErrorCode.STOCK_DUPLICATE_PRODUCT);
            Product product = products.get(requested.productId());
            if (product == null) throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
            StockTransferLine line = new StockTransferLine();
            line.setTransfer(transfer);
            line.setProduct(product);
            line.setQuantity(requested.quantity());
            transfer.getLines().add(line);
        }
        return toResponse(transferRepository.save(transfer));
    }

    @Transactional
    public TransferResponse ship(int transferId) {
        StockTransfer transfer = require(transferId, StockTransferStatus.DRAFT);
        access.require(transfer.getFrom().getWarehouseId());
        transfer.setStatus(StockTransferStatus.SHIPPED);
        transfer.setShippedAt(LocalDateTime.now(clock));
        transferRepository.saveAndFlush(transfer); // tăng version trước khi trừ kho: bấm hai lần chỉ một lần được

        Map<Integer, Integer> deltas = new TreeMap<>();
        transfer.getLines().forEach(l -> deltas.put(l.getProduct().getProductId(), -l.getQuantity()));
        ledger.post(transfer.getFrom().getWarehouseId(), deltas, StockMovementType.TRANSFER_OUT, transfer.getCode(),
                "Chuyển đến " + transfer.getTo().getName());
        return toResponse(transfer);
    }

    @Transactional
    public TransferResponse receive(int transferId, ReceiveTransferRequest request) {
        StockTransfer transfer = require(transferId, StockTransferStatus.SHIPPED);
        access.require(transfer.getTo().getWarehouseId());

        Map<Integer, Integer> received = new TreeMap<>();
        for (ReceiveTransferRequest.Line line : request.lines()) {
            if (received.put(line.productId(), line.quantity()) != null) {
                throw new AppException(ErrorCode.STOCK_DUPLICATE_PRODUCT);
            }
        }
        boolean missing = false;
        for (StockTransferLine line : transfer.getLines()) {
            Integer quantity = received.get(line.getProduct().getProductId());
            if (quantity == null || quantity > line.getQuantity()) throw new AppException(ErrorCode.TRANSFER_RECEIVED_INVALID);
            missing |= quantity < line.getQuantity();
            line.setReceivedQuantity(quantity);
        }
        if (received.size() != transfer.getLines().size()) throw new AppException(ErrorCode.TRANSFER_RECEIVED_INVALID);
        boolean hasNote = request.note() != null && !request.note().isBlank();
        if (missing && !hasNote) throw new AppException(ErrorCode.TRANSFER_MISSING_NOTE);

        transfer.setReceiveNote(hasNote ? request.note().trim() : null);
        finish(transfer, StockTransferStatus.RECEIVED);
        ledger.post(transfer.getTo().getWarehouseId(), received, StockMovementType.TRANSFER_IN, transfer.getCode(),
                "Chuyển từ " + transfer.getFrom().getName());
        return toResponse(transfer);
    }

    /** Huỷ phiếu nháp, hoặc phiếu đã xuất nhưng chưa nhận (hàng quay về kho đi). */
    @Transactional
    public TransferResponse cancel(int transferId) {
        StockTransfer transfer = require(transferId, StockTransferStatus.DRAFT, StockTransferStatus.SHIPPED);
        access.require(transfer.getFrom().getWarehouseId());
        boolean shipped = transfer.getStatus() == StockTransferStatus.SHIPPED;
        finish(transfer, StockTransferStatus.CANCELLED);
        if (shipped) {
            Map<Integer, Integer> deltas = new TreeMap<>();
            transfer.getLines().forEach(l -> deltas.put(l.getProduct().getProductId(), l.getQuantity()));
            ledger.post(transfer.getFrom().getWarehouseId(), deltas, StockMovementType.TRANSFER_RETURN, transfer.getCode(),
                    "Huỷ chuyển đến " + transfer.getTo().getName());
        }
        return toResponse(transfer);
    }

    private StockTransfer require(int transferId, StockTransferStatus... allowed) {
        StockTransfer transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new AppException(ErrorCode.TRANSFER_NOT_FOUND));
        if (!List.of(allowed).contains(transfer.getStatus())) throw new AppException(ErrorCode.TRANSFER_WRONG_STATUS);
        return transfer;
    }

    private void finish(StockTransfer transfer, StockTransferStatus status) {
        transfer.setStatus(status);
        transfer.setFinishedAt(LocalDateTime.now(clock));
        transferRepository.saveAndFlush(transfer);
    }

    private TransferResponse toResponse(StockTransfer t) {
        boolean allowed = CurrentUser.hasAuthority(InventoryPermissions.TRANSFER);
        boolean source = allowed && access.covers(t.getFrom());
        boolean target = allowed && access.covers(t.getTo());
        boolean draft = t.getStatus() == StockTransferStatus.DRAFT;
        boolean shipped = t.getStatus() == StockTransferStatus.SHIPPED;
        return new TransferResponse(t.getTransferId(), t.getCode(), t.getFrom().getWarehouseId(), t.getFrom().getName(),
                t.getTo().getWarehouseId(), t.getTo().getName(), t.getStatus(), t.getNote(), t.getReceiveNote(),
                t.getCreatedAt(), t.getShippedAt(), t.getFinishedAt(),
                t.getLines().stream().map(l -> new TransferResponse.Line(l.getProduct().getProductId(),
                        l.getProduct().getName(), l.getQuantity(), l.getReceivedQuantity())).toList(),
                draft && source, shipped && target, (draft || shipped) && source);
    }
}
