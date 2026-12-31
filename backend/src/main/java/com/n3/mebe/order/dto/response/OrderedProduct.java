package com.n3.mebe.order.dto.response;

import com.n3.mebe.order.entity.OrderDetail;

/** Sản phẩm như lúc mua. Muốn biết giá, tồn hiện tại thì hỏi module catalog theo productId. */
public record OrderedProduct(int productId, String name, String images) {

    public static OrderedProduct of(OrderDetail detail) {
        return new OrderedProduct(detail.getProductId(), detail.getProductName(), detail.getProductImage());
    }
}
