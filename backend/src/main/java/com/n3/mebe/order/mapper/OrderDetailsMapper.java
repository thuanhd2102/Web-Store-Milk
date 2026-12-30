package com.n3.mebe.order.mapper;

import com.n3.mebe.catalog.dto.response.ProductSummaryResponse;
import com.n3.mebe.catalog.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderDetailsResponse;
import com.n3.mebe.order.entity.OrderDetail;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderDetailsMapper {

    private final ProductMapper productMapper;

    public OrderDetailsResponse toResponse(OrderDetail orderDetail, OrderResponse orderResponse) {
        OrderDetailsResponse response = new OrderDetailsResponse();
        response.setOdId(orderDetail.getOdId());
        response.setOrder(orderResponse);
        response.setProduct(asBought(orderDetail));
        response.setQuantity(orderDetail.getQuantity());
        response.setPrice(orderDetail.getPrice());
        response.setSalePrice(orderDetail.getSalePrice());
        return response;
    }

    /** Link vẫn dẫn tới sản phẩm hiện tại, nhưng tên và ảnh là của lúc mua. */
    private ProductSummaryResponse asBought(OrderDetail detail) {
        ProductSummaryResponse now = productMapper.toSummary(detail.getProduct());
        return now == null ? null : new ProductSummaryResponse(now.productId(), detail.getProductName(), now.slug(),
                detail.getProductImage(), now.price(), now.salePrice(), now.status());
    }
}
