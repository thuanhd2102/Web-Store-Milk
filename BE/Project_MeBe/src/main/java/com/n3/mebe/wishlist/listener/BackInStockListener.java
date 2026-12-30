package com.n3.mebe.wishlist.listener;

import com.n3.mebe.inventory.event.ProductBackInStockEvent;
import com.n3.mebe.wishlist.service.IWishListService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Có hàng trở lại thì gửi mail cho khách đã đặt trước. Mail lỗi chỉ ghi log, phiếu kho vẫn giữ nguyên. */
@Slf4j
@Component
@RequiredArgsConstructor
public class BackInStockListener {

    private final IWishListService wishListService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBackInStock(ProductBackInStockEvent event) {
        try {
            wishListService.notifyBackInStock(event.productId());
        } catch (RuntimeException e) {
            log.error("Không gửi được mail báo có hàng cho sản phẩm {}", event.productId(), e);
        }
    }
}
