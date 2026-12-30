package com.n3.mebe.inventory.controller;

import com.n3.mebe.inventory.dto.WarehouseRequest;
import com.n3.mebe.inventory.dto.WarehouseResponse;
import com.n3.mebe.inventory.service.WarehouseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/warehouses")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('inventory:read', 'inventory:warehouse:manage')")
    public List<WarehouseResponse> list() {
        return warehouseService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('inventory:warehouse:manage')")
    public WarehouseResponse create(@Valid @RequestBody WarehouseRequest request) {
        return warehouseService.create(request);
    }

    @PutMapping("/{warehouseId}")
    @PreAuthorize("hasAuthority('inventory:warehouse:manage')")
    public WarehouseResponse update(@PathVariable int warehouseId, @Valid @RequestBody WarehouseRequest request) {
        return warehouseService.update(warehouseId, request);
    }

    @PutMapping("/{warehouseId}/online-source")
    @PreAuthorize("hasAuthority('inventory:warehouse:manage')")
    public String setOnlineSource(@PathVariable int warehouseId) {
        warehouseService.setOnlineSource(warehouseId);
        return "Đã đổi kho bán online";
    }
}
