package com.n3.mebe.wishlist.service.impl;

import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.wishlist.entity.WishList;
import com.n3.mebe.wishlist.entity.WishListStatus;
import com.n3.mebe.wishlist.repository.IWishListRepository;
import com.n3.mebe.wishlist.service.WishListMailer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WishListServiceTest {

    @Mock IWishListRepository wishLists;
    @Mock WishListMailer mail;
    @InjectMocks WishListService service;

    @Test
    void nightlyJob_stillNotEnough_keepsWaitingAndSendsNothing() {
        WishList waiting = waiting(5, 2);
        when(wishLists.findWishListsByEstimatedDate(any(), eq(WishListStatus.WAITING))).thenReturn(List.of(waiting));

        service.updateWishListStatus();

        assertThat(waiting.getStatus()).isEqualTo(WishListStatus.WAITING);
        assertThat(waiting.getEstimatedDate()).isAfter(new Date());
        verify(mail, never()).sendBackInStock(any());
    }

    @Test
    void nightlyJob_oneMailFails_othersStillNotified() {
        WishList failed = waiting(1, 2);
        WishList sent = waiting(2, 2);
        when(wishLists.findWishListsByEstimatedDate(any(), eq(WishListStatus.WAITING))).thenReturn(List.of(failed, sent));
        doThrow(new AppException(ErrorCode.MAIL_SEND_FAILED)).when(mail).sendBackInStock(failed);

        service.updateWishListStatus();

        assertThat(failed.getStatus()).isEqualTo(WishListStatus.WAITING);
        assertThat(sent.getStatus()).isEqualTo(WishListStatus.AVAILABLE);
    }

    @Test
    void backInStock_onlyNotifiesCustomersWhoCanBuyAllTheyWant() {
        WishList enough = waiting(2, 2);
        WishList tooMany = waiting(5, 2);
        when(wishLists.findWishListsByProduct(10, WishListStatus.WAITING)).thenReturn(List.of(enough, tooMany));

        service.notifyBackInStock(10);

        assertThat(enough.getStatus()).isEqualTo(WishListStatus.AVAILABLE);
        assertThat(tooMany.getStatus()).isEqualTo(WishListStatus.WAITING);
        verify(mail, never()).sendBackInStock(tooMany);
    }

    private static WishList waiting(int wanted, int inStock) {
        Product product = new Product();
        product.setQuantity(inStock);
        WishList wishList = new WishList();
        wishList.setProduct(product);
        wishList.setQuantity(wanted);
        wishList.setStatus(WishListStatus.WAITING);
        return wishList;
    }
}
