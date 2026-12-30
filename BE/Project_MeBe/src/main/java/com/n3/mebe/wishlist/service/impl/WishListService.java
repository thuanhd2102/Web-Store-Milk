package com.n3.mebe.wishlist.service.impl;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.service.IUserService;
import com.n3.mebe.wishlist.dto.request.WishListRequest;
import com.n3.mebe.wishlist.dto.response.WishListResponse;
import com.n3.mebe.wishlist.entity.WishList;
import com.n3.mebe.wishlist.entity.WishListStatus;
import com.n3.mebe.wishlist.mapper.WishListMapper;
import com.n3.mebe.wishlist.repository.IWishListRepository;
import com.n3.mebe.wishlist.service.IWishListService;
import com.n3.mebe.wishlist.service.WishListMailer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WishListService implements IWishListService {

    /** Bao lâu thì xem lại một yêu cầu chưa có hàng. */
    private static final Duration RECHECK_AFTER = Duration.ofDays(1);

    private final IWishListRepository wishListRepository;

    private final IUserService userService;

    private final IProductService productService;

    private final WishListMailer mailer;

    private final WishListMapper wishListMapper;

    @Override
    public List<WishListResponse> getWishListResponsesAll() {
        return toResponses(wishListRepository.findAll());
    }

    @Override
    public List<WishListResponse> getWishListResponse(int userId) {
        return toResponses(wishListRepository.findByUserUserId(userId));
    }

    @Override
    public List<WishListResponse> getWishListResponseByProductID(int productId) {
        return toResponses(wishListRepository.findWishListsByProduct(productId, WishListStatus.WAITING));
    }

    @Override
    @Transactional
    public boolean addWishList(WishListRequest request) {
        Product product = productService.getProductById(request.getProductId());
        if (product.getStatus() != ProductStatus.OUT_OF_STOCK) {
            throw new AppException(ErrorCode.PRODUCT_QUANTITY_NOT_OUT);
        }
        WishList wishList = new WishList();
        wishList.setUser(userService.getUserById(request.getUserId()));
        wishList.setProduct(product);
        wishList.setStatus(WishListStatus.WAITING);
        wishList.setQuantity(request.getQuantity());
        wishList.setTotalAmount(request.getTotalAmount());
        wishList.setEstimatedDate(nextCheck());
        Date now = new Date();
        wishList.setCreatedAt(now);
        wishList.setUpdatedAt(now);
        wishListRepository.save(wishList);
        try {
            mailer.queueRegistered(wishList);
        } catch (RuntimeException e) {
            log.warn("Không tạo được mail xác nhận cho yêu cầu {}", wishList.getWishlistId(), e);
        }
        return true;
    }

    @Override
    @Transactional
    public void notifyBackInStock(int productId) {
        wishListRepository.findWishListsByProduct(productId, WishListStatus.WAITING).stream()
                .filter(WishListService::isAvailable).forEach(this::notifyAvailable);
    }

    /** Mỗi nửa đêm xem lại các yêu cầu tới hẹn; phòng khi lần báo lúc nhập kho bị lỗi. */
    @Scheduled(cron = "0 0 0 * * ?", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "wishlist-recheck", lockAtLeastFor = "PT1M")
    @Transactional
    public void updateWishListStatus() {
        for (WishList wishList : wishListRepository.findWishListsByEstimatedDate(new Date(), WishListStatus.WAITING)) {
            if (isAvailable(wishList)) {
                notifyAvailable(wishList);
            } else {
                wishList.setEstimatedDate(nextCheck());
                wishList.setUpdatedAt(new Date());
                wishListRepository.save(wishList);
            }
        }
    }

    private static boolean isAvailable(WishList wishList) {
        return wishList.getProduct().getQuantity() >= wishList.getQuantity();
    }

    /** Tạo mail lỗi thì khách vẫn ở trạng thái chờ để lần sau gửi lại, và không chặn những khách còn lại. */
    private void notifyAvailable(WishList wishList) {
        wishList.setStatus(WishListStatus.AVAILABLE); // nội dung mail có ghi trạng thái
        try {
            mailer.queueBackInStock(wishList);
            wishList.setUpdatedAt(new Date());
        } catch (RuntimeException e) {
            log.error("Không tạo được mail báo có hàng cho yêu cầu {}", wishList.getWishlistId(), e);
            wishList.setStatus(WishListStatus.WAITING);
        }
        wishListRepository.save(wishList);
    }

    private List<WishListResponse> toResponses(List<WishList> wishLists) {
        return wishLists.stream().map(wishListMapper::toResponse).toList();
    }

    private static Date nextCheck() {
        return new Date(System.currentTimeMillis() + RECHECK_AFTER.toMillis());
    }
}
