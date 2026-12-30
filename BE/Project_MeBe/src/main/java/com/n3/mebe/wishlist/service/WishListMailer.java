package com.n3.mebe.wishlist.service;

import com.n3.mebe.notification.dto.MailMessage;
import com.n3.mebe.shared.config.ClockConfig;
import com.n3.mebe.notification.service.IMailService;
import com.n3.mebe.wishlist.entity.WishList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class WishListMailer {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ClockConfig.BUSINESS_ZONE);

    private final IMailService mailService;

    public void queueRegistered(WishList wishList) {
        Map<String, Object> props = commonProps(wishList);
        props.put("estimatedDate", DATE.format(wishList.getEstimatedDate()));
        mailService.enqueue(new MailMessage(wishList.getUser().getEmail(), "XÁC NHẬN ĐÃ ĐĂNG KÝ NHẬN THÔNG TIN",
                "wishList", props));
    }

    public void queueBackInStock(WishList wishList) {
        Map<String, Object> props = commonProps(wishList);
        props.put("price", wishList.getProduct().getPrice());
        mailService.enqueue(new MailMessage(wishList.getUser().getEmail(), "THÔNG BÁO ĐÃ CÓ HÀNG", "wishListDONE", props));
    }

    private static Map<String, Object> commonProps(WishList wishList) {
        Map<String, Object> props = new HashMap<>();
        props.put("firstName", wishList.getUser().getFirstName());
        props.put("lastName", wishList.getUser().getLastName());
        props.put("email", wishList.getUser().getEmail());
        props.put("status", wishList.getStatus().getLabel());
        props.put("wishListId", wishList.getWishlistId());
        props.put("name", wishList.getProduct().getName());
        props.put("img", wishList.getProduct().getImages());
        props.put("quantity", wishList.getQuantity());
        props.put("totalAmount", wishList.getTotalAmount());
        return props;
    }
}
