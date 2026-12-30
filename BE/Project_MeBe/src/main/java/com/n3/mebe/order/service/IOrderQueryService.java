package com.n3.mebe.order.service;

import com.n3.mebe.order.dto.response.OrderContactResponse;
import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderTrackingResponse;

import java.util.List;
import java.util.Optional;

/** Đọc đơn hàng. Đặt, huỷ, đổi trạng thái: {@link IOrderService}. */
public interface IOrderQueryService {

    List<OrderResponse> getOrdersList();

    List<OrderResponse> getOrdersOfUser(int userId);

    List<OrderResponse> getOrdersListEmail(String email);

    List<OrderResponse> getOrdersListPhone(String phone);

    OrderResponse getOrderResponse(int orderId);

    OrderResponse getOrderCodeResponse(String code);

    List<OrderDetailsResponse> getOrderDetailsById(int orderId);

    OrderTrackingResponse getTracking(int userId);

    /** Người nhận trên đơn đầu tiên đặt bằng email này. */
    Optional<OrderContactResponse> findFirstContact(String email);
}
