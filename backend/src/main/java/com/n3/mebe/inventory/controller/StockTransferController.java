package com.n3.mebe.inventory.controller;

import com.n3.mebe.inventory.dto.ReceiveTransferRequest;
import com.n3.mebe.inventory.dto.TransferRequest;
import com.n3.mebe.inventory.dto.TransferResponse;
import com.n3.mebe.inventory.entity.StockTransferStatus;
import com.n3.mebe.inventory.service.StockTransferService;
import com.n3.mebe.shared.dto.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stock-transfers")
@RequiredArgsConstructor
public class StockTransferController {

    private final StockTransferService transferService;

    @GetMapping
    @PreAuthorize("hasAuthority('inventory:read')")
    public PageResponse<TransferResponse> search(@RequestParam(required = false) StockTransferStatus status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return transferService.search(status, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('inventory:transfer')")
    public TransferResponse create(@Valid @RequestBody TransferRequest request) {
        return transferService.create(request);
    }

    @PostMapping("/{transferId}/ship")
    @PreAuthorize("hasAuthority('inventory:transfer')")
    public TransferResponse ship(@PathVariable int transferId) {
        return transferService.ship(transferId);
    }

    @PostMapping("/{transferId}/receive")
    @PreAuthorize("hasAuthority('inventory:transfer')")
    public TransferResponse receive(@PathVariable int transferId, @Valid @RequestBody ReceiveTransferRequest request) {
        return transferService.receive(transferId, request);
    }

    @PostMapping("/{transferId}/cancel")
    @PreAuthorize("hasAuthority('inventory:transfer')")
    public TransferResponse cancel(@PathVariable int transferId) {
        return transferService.cancel(transferId);
    }
}
