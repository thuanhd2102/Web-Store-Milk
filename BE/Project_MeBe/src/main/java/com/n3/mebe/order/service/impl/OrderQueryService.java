package com.n3.mebe.order.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.order.dto.response.OrderContactResponse;
import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderTrackingResponse;
import com.n3.mebe.order.dto.response.OrderTrackingResponse.TrackedItem;
import com.n3.mebe.order.dto.response.OrderTrackingResponse.TrackedOrder;
import com.n3.mebe.order.dto.response.OrderTrackingResponse.TrackedProduct;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.order.entity.OrderDetail;
import com.n3.mebe.order.mapper.OrderDetailsMapper;
import com.n3.mebe.order.mapper.OrderMapper;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.order.service.IOrderQueryService;
import com.n3.mebe.shared.dto.PageResponse;
import com.n3.mebe.shared.dto.Paging;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryService implements IOrderQueryService {

    private final IOrderRepository orderRepository;

    private final IOrderDetailsRepository orderDetailsRepository;

    private final OrderMapper orderMapper;

    private final OrderDetailsMapper orderDetailsMapper;

    @Override
    public List<OrderResponse> getOrdersList() {
        return toResponses(orderRepository.findAll());
    }

    @Override
    public PageResponse<OrderResponse> getOrdersPage(int page, int size) {
        return PageResponse.of(orderRepository.findAll(Paging.of(page, size, Sort.by(Sort.Direction.DESC, "orderId")))
                .map(orderMapper::toResponse));
    }

    @Override
    public List<OrderResponse> getOrdersOfUser(int userId) {
        return toResponses(orderRepository.findByUserUserId(userId));
    }

    @Override
    public List<OrderResponse> getOrdersListEmail(String email) {
        return toResponses(orderRepository.findByUserEmail(email));
    }

    @Override
    public List<OrderResponse> getOrdersListPhone(String phone) {
        return toResponses(orderRepository.findByUserPhoneNumber(phone));
    }

    @Override
    public OrderResponse getOrderResponse(int orderId) {
        return orderMapper.toResponse(orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NO_EXIST)));
    }

    @Override
    public OrderResponse getOrderCodeResponse(String code) {
        Order order = orderRepository.findByOrderCode(code);
        if (order == null) {
            throw new AppException(ErrorCode.ORDER_NO_EXIST);
        }
        return orderMapper.toResponse(order);
    }

    @Override
    public List<OrderDetailsResponse> getOrderDetailsById(int orderId) {
        OrderResponse order = getOrderResponse(orderId);
        return orderDetailsRepository.findByOrderOrderId(orderId).stream()
                .map(detail -> orderDetailsMapper.toResponse(detail, order)).toList();
    }

    @Override
    public OrderTrackingResponse getTracking(int userId) {
        // 1 query lấy đơn + chi tiết + sản phẩm
        return new OrderTrackingResponse(userId, orderRepository.findWithDetailsByUserId(userId).stream()
                .map(o -> new TrackedOrder(o.getOrderId(), o.getStatus(), o.getCreatedAt(), o.getTotalAmount(),
                        o.getOrderDetails().stream().map(OrderQueryService::toTrackedItem).toList()))
                .toList());
    }

    @Override
    public Optional<OrderContactResponse> findFirstContact(String email) {
        return Optional.ofNullable(orderRepository.findFirstByEmailOrderByCreatedAtAsc(email))
                .map(o -> new OrderContactResponse(o.getFirstName(), o.getLastName(), o.getEmail(), o.getPhoneNumber()));
    }

    private List<OrderResponse> toResponses(List<Order> orders) {
        return orders.stream().map(orderMapper::toResponse).toList();
    }

    private static TrackedItem toTrackedItem(OrderDetail detail) {
        Product product = detail.getProduct();
        return new TrackedItem(detail.getOdId(),
                new TrackedProduct(product.getProductId(), product.getSlug(), detail.getProductName(),
                        detail.getProductImage()),
                detail.getQuantity(), detail.getPrice(), detail.getSalePrice());
    }
}
