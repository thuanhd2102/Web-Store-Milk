package com.n3.mebe.wishlist.mapper;

import com.n3.mebe.catalog.mapper.ProductMapper;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.wishlist.dto.response.WishListResponse;
import com.n3.mebe.wishlist.dto.response.WishListUserResponse;
import com.n3.mebe.wishlist.entity.WishList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WishListMapper {

    private final ProductMapper productMapper;

    public WishListResponse toResponse(WishList wishList) {
        WishListResponse response = new WishListResponse();
        response.setUser(toUserResponse(wishList.getUser()));
        response.setProduct(productMapper.toResponse(wishList.getProduct()));
        response.setStatus(wishList.getStatus());
        response.setQuantity(wishList.getQuantity());
        response.setTotalAmount(wishList.getTotalAmount());
        response.setEstimatedDate(wishList.getEstimatedDate());
        response.setCreatedAt(wishList.getCreatedAt());
        response.setUpdatedAt(wishList.getUpdatedAt());
        return response;
    }

    private static WishListUserResponse toUserResponse(User user) {
        if (user == null) {
            return null;
        }
        WishListUserResponse response = new WishListUserResponse();
        response.setId(user.getUserId());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setBirthOfDate(user.getBirthOfDate());
        response.setPhoneNumber(user.getPhoneNumber());
        response.setPoint(user.getPoint());
        return response;
    }
}
