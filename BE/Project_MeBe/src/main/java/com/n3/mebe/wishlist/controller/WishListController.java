package com.n3.mebe.wishlist.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.wishlist.dto.request.WishListRequest;
import com.n3.mebe.wishlist.dto.response.WishListResponse;
import com.n3.mebe.wishlist.service.IWishListService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class WishListController {

    private final IWishListService wishListService;


    /**
     * Request from client
     *
     */
    @PreAuthorize("@access.isSelfOr(#wishListRequest.userId, 'user:update:all')")
    @PostMapping({"/api/v1/wishlists", "/wishlist/create"})
    String createWishList(@Valid @RequestBody WishListRequest wishListRequest) {
        String msg;
        
        if (wishListService.addWishList(wishListRequest)) {
            msg = "Create WishList successfully ";
        } else {
            msg = "Create WishList failed";
        }
        return msg;
    }


    /**
     * Response from client
     *
     */

    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/wishlists", "/wishlist/list"})
    List<WishListResponse> getWishList() {
        return wishListService.getWishListResponsesAll();
    }

    @PreAuthorize("@access.isSelfOr(#id, 'user:read:all')")
    @GetMapping({"/api/v1/users/{id}/wishlists", "/wishlist/userId={id}"})
    List<WishListResponse> getWishList(@PathVariable("id") int id) {
        return wishListService.getWishListResponse(id);
    }

    // Có email, số điện thoại của từng khách
    @PreAuthorize("hasAuthority('user:read:all')")
    @GetMapping({"/api/v1/wishlists/product/{id}", "/wishlist/productId={id}"})
    List<WishListResponse> getWishListByWLId(@PathVariable("id") int productId) {
        return wishListService.getWishListResponseByProductID(productId);
    }

}
