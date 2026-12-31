package com.n3.mebe.order.mapper;

import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.dto.response.OrderedProduct;
import com.n3.mebe.order.entity.OrderDetail;
import org.springframework.stereotype.Component;

@Component
public class OrderDetailsMapper {

    public OrderDetailsResponse toResponse(OrderDetail orderDetail, OrderResponse orderResponse) {
        OrderDetailsResponse response = new OrderDetailsResponse();
        response.setOdId(orderDetail.getOdId());
        response.setOrder(orderResponse);
        response.setProduct(OrderedProduct.of(orderDetail));
        response.setQuantity(orderDetail.getQuantity());
        response.setPrice(orderDetail.getPrice());
        response.setSalePrice(orderDetail.getSalePrice());
        return response;
    }
}
