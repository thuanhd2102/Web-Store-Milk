package com.n3.mebe.order.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.service.IOrderQueryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class OrderDetailsController {

    private final IOrderQueryService orderQueryService;

    /**
     * Response from Client
     *
     */

    @PreAuthorize("@access.can('order:read', 'order', #orderId)")
    @GetMapping({"/api/v1/orders/{id}/details", "/order_details/list/orderId={id}"})
    List<OrderDetailsResponse> getListOrderDetailsByOrderId(@PathVariable("id") int orderId) {
        return orderQueryService.getOrderDetailsById(orderId);
    }

}
