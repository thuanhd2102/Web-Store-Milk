package com.n3.mebe.voucher.mapper;

import com.n3.mebe.voucher.dto.response.VoucherResponse;
import com.n3.mebe.voucher.entity.Voucher;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class VoucherMapper {

    public VoucherResponse toResponse(Voucher voucher) {
        if (voucher == null) {
            return null;
        }
        VoucherResponse response = new VoucherResponse();
        response.setVoucherId(voucher.getVoucherId());
        response.setVoucherCode(voucher.getVoucherCode());
        response.setDiscountType(voucher.getDiscountType());
        response.setDiscountValue(voucher.getDiscountValue());
        response.setName(voucher.getName());
        response.setCost(voucher.getCost());
        response.setQuantity(voucher.getQuantity());
        response.setMinimumApply(voucher.getMinimumApply());
        response.setMaxDiscount(voucher.getMaxDiscount());
        response.setActive(voucher.isActive());
        response.setPublic(voucher.isPublic());
        response.setStartDate(voucher.getStartDate());
        response.setEndDate(voucher.getEndDate());
        response.setCreateAt(voucher.getCreateAt());
        response.setUpdateAt(voucher.getUpdateAt());
        return response;
    }

    public List<VoucherResponse> toResponseList(List<Voucher> vouchers) {
        return vouchers.stream().map(this::toResponse).toList();
    }
}
