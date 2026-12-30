package com.n3.mebe.inventory.controller;

import com.n3.mebe.inventory.dto.AdjustmentResponse;
import com.n3.mebe.inventory.dto.MinStockRequest;
import com.n3.mebe.inventory.dto.MovementRow;
import com.n3.mebe.inventory.dto.StockAdjustmentRequest;
import com.n3.mebe.inventory.dto.StockFilter;
import com.n3.mebe.inventory.dto.StockRow;
import com.n3.mebe.inventory.service.StockAdminService;
import com.n3.mebe.shared.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockAdminService stockAdminService;

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read')")
    public PageResponse<StockRow> search(@RequestParam int warehouseId, @RequestParam(required = false) String q,
                                         @RequestParam(defaultValue = "ALL") StockFilter filter,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return stockAdminService.search(warehouseId, q, filter, page, size);
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAuthority('inventory:read')")
    public PageResponse<MovementRow> movements(@RequestParam int warehouseId,
                                               @RequestParam(required = false) Integer productId,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return stockAdminService.movements(warehouseId, productId, page, size);
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('inventory:adjust')")
    public AdjustmentResponse adjust(@Valid @RequestBody StockAdjustmentRequest request) {
        return stockAdminService.adjust(request);
    }

    @PutMapping("/min")
    @PreAuthorize("hasAuthority('inventory:adjust')")
    public String setMinStock(@Valid @RequestBody MinStockRequest request) {
        stockAdminService.setMinStock(request);
        return "Đã lưu mức tối thiểu";
    }
}
