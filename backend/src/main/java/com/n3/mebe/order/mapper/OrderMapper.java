package com.n3.mebe.order.mapper;

import com.n3.mebe.order.dto.response.OrderResponse;
import com.n3.mebe.order.dto.response.OrderUserResponse;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.mapper.AddressMapper;
import com.n3.mebe.voucher.mapper.VoucherMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderMapper {

    private final VoucherMapper voucherMapper;

    private final AddressMapper addressMapper;

    public OrderResponse toResponse(Order order) {
        OrderResponse response = new OrderResponse();
        response.setOrderId(order.getOrderId());
        response.setFirstName(order.getFirstName());
        response.setLastName(order.getLastName());
        response.setEmail(order.getEmail());
        response.setPhoneNumber(order.getPhoneNumber());
        response.setOrderCode(order.getOrderCode());
        response.setShipAddress(order.getShipAddress());
        response.setStatus(order.getStatus());
        response.setSubtotal(order.getSubtotal());
        response.setDiscountAmount(order.getDiscountAmount());
        response.setShippingFee(order.getShippingFee());
        response.setTotalAmount(order.getTotalAmount());
        response.setVoucherCode(order.getVoucherCode());
        response.setOrderType(order.getOrderType());
        response.setPaymentStatus(order.getPaymentStatus());
        response.setNote(order.getNote());
        response.setCreatedAt(order.getCreatedAt());
        response.setUpdatedAt(order.getUpdatedAt());
        response.setVoucher(voucherMapper.toResponse(order.getVoucher()));
        response.setUser(toUserResponse(order.getUser()));
        return response;
    }

    /** Đơn của khách vãng lai không có user. */
    private OrderUserResponse toUserResponse(User user) {
        if (user == null) {
            return null;
        }
        OrderUserResponse response = new OrderUserResponse();
        response.setId(user.getUserId());
        response.setAvatar(user.getAvatar());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole());
        response.setBirthOfDate(user.getBirthOfDate());
        response.setPhoneNumber(user.getPhoneNumber());
        response.setPoint(user.getPoint());
        response.setCreateAt(user.getCreateAt());
        response.setUpdateAt(user.getUpdateAt());
        response.setDeleteAt(user.getDeleteAt());
        response.setListAddress(addressMapper.toUserAddressResponseList(user.getListAddress()));
        return response;
    }
}
