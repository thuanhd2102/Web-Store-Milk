package com.n3.mebe.wishlist.service;

import com.n3.mebe.wishlist.dto.request.WishListRequest;
import com.n3.mebe.wishlist.dto.response.WishListResponse;

import java.util.List;

public interface IWishListService {

    List<WishListResponse> getWishListResponsesAll();

    List<WishListResponse> getWishListResponse(int userId);

    /** Các yêu cầu đang chờ hàng của một sản phẩm. */
    List<WishListResponse> getWishListResponseByProductID(int productId);

    boolean addWishList(WishListRequest request);

    /** Sản phẩm vừa có hàng: báo cho những khách đang chờ mà kho đủ số lượng họ cần. */
    void notifyBackInStock(int productId);
}
