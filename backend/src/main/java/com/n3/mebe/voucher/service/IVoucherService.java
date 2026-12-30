package com.n3.mebe.voucher.service;


import com.n3.mebe.voucher.dto.request.VoucherRequest;
import com.n3.mebe.voucher.dto.response.VoucherResponse;
import com.n3.mebe.voucher.entity.Voucher;

import java.math.BigDecimal;
import java.util.List;

public interface IVoucherService {

    Voucher getVoucherById(int id);

    Voucher getVoucherByCode(String code);

    boolean checkUsedVoucher(String code, int userId);

    /**
     * Kiểm tra voucher dùng được cho đơn có tạm tính {@code subtotal} và tính tiền giảm. Không trừ lượt.
     * @param userId id member, null nếu là khách vãng lai
     */
    VoucherDiscount quoteDiscount(int voucherId, BigDecimal subtotal, Integer userId);

    /** Như {@link #quoteDiscount} rồi trừ 1 lượt (nguyên tử). Phải chạy trong transaction đặt hàng. */
    VoucherDiscount applyForOrder(int voucherId, BigDecimal subtotal, Integer userId);

    boolean createVoucher(VoucherRequest request);

    boolean updateVoucher(int id , VoucherRequest request);

    boolean setActive(int id, boolean status);

    boolean setPublic(int id, boolean status);

    void deleteVoucher(int id);

    VoucherResponse getVoucherByIdResponse(int id);

    VoucherResponse getVoucherByCodeResponse(String code);

    List<VoucherResponse> searchVoucherByName(String name);

    List<VoucherResponse> getListVoucherResponseAll();
}
