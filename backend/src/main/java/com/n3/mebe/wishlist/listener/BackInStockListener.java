package com.n3.mebe.wishlist.listener;

import com.n3.mebe.inventory.api.ProductBackInStockEvent;
import com.n3.mebe.wishlist.service.IWishListService;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Có hàng trở lại thì gửi mail cho khách đã đặt trước. Lỗi thì phiếu kho vẫn giữ nguyên và event được chạy lại. */
@Component
@RequiredArgsConstructor
public class BackInStockListener {

    private final IWishListService wishListService;

    @ApplicationModuleListener
    public void onBackInStock(ProductBackInStockEvent event) {
        wishListService.notifyBackInStock(event.productId());
    }
}
