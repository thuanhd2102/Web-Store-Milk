package com.n3.mebe.order.controller;

import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderTrackingResponse;
import com.n3.mebe.order.service.IOrderQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Đơn hàng của một khách. */
@RestController
@RequiredArgsConstructor
public class CustomerOrderController {

    private final IOrderQueryService orderQueryService;

    @PreAuthorize("@access.isSelfOr(#userId, 'order:read:all')")
    @GetMapping({"/api/v1/users/{userId}/orders", "/order/userId={userId}"})
    public List<OrderResponse> getOrdersOfUser(@PathVariable("userId") int userId) {
        return orderQueryService.getOrdersOfUser(userId);
    }

    @PreAuthorize("@access.isSelfOr(#userId, 'user:read:all')")
    @GetMapping({"/api/v1/users/{userId}/order-tracking", "/user/tracking/{userId}"})
    public OrderTrackingResponse getTracking(@PathVariable("userId") int userId) {
        return orderQueryService.getTracking(userId);
    }
}
