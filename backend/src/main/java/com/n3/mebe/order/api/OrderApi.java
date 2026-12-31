package com.n3.mebe.order.api;

import java.util.Optional;

/** Cửa vào module order cho các module khác. */
public interface OrderApi {

    /** Người nhận ghi trên đơn đầu tiên đặt bằng email này. */
    Optional<OrderContactResponse> findFirstContact(String email);
}
