package com.n3.mebe.voucher.service.impl;

import lombok.RequiredArgsConstructor;


import com.n3.mebe.voucher.dto.request.VoucherRequest;
import com.n3.mebe.voucher.dto.response.VoucherResponse;
import com.n3.mebe.voucher.entity.Voucher;
import com.n3.mebe.shared.config.ClockConfig;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.voucher.mapper.VoucherMapper;
import com.n3.mebe.voucher.repository.IVoucherRepository;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.voucher.api.VoucherDiscount;
import com.n3.mebe.voucher.api.VoucherUsage;
import com.n3.mebe.shared.util.DataUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VoucherService implements IVoucherService {


    private final IVoucherRepository iVoucherRepository;

    private final VoucherUsage voucherUsage;

    private final VoucherMapper voucherMapper;

    private final Clock clock;

    // <editor-fold default state="collapsed" desc="get Voucher By Id">
    @Override
    public Voucher getVoucherById(int id) {
        return iVoucherRepository.findById(id)
                .orElseThrow(()-> new AppException(ErrorCode.VOUCHER_NO_EXIST));
    }
    // </editor-fold>

    // <editor-fold default state="collapsed" desc="get Voucher By Code">
    @Override
    public Voucher getVoucherByCode(String code) {
        Voucher voucher = iVoucherRepository.findByVoucherCode(code);
        if(voucher != null){
            return voucher;
        }else {
            throw new AppException(ErrorCode.VOUCHER_CODE_NO_EXIST);
        }
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Check Used Voucher">
    @Override
    public boolean checkUsedVoucher(String code, int userId) {
        boolean check = voucherUsage.hasUsed(userId, getVoucherByCode(code).getVoucherId());
        if (check){
            throw new AppException(ErrorCode.VOUCHER_USED);
        }else
            return check;
    }
    // </editor-fold>

    // <editor-fold default state="collapsed" desc="Discount for order">
    static final String TYPE_PERCENTAGE = "Percentage";
    static final String TYPE_FIXED_AMOUNT = "Fixed Amount";

    @Override
    public VoucherDiscount quoteDiscount(int voucherId, BigDecimal subtotal, Integer userId) {
        Voucher voucher = getVoucherById(voucherId);

        if (!voucher.isActive()) {
            throw new AppException(ErrorCode.VOUCHER_INACTIVE);
        }
        Instant now = clock.instant();
        if ((voucher.getStartDate() != null && now.isBefore(voucher.getStartDate()))
                || (voucher.getEndDate() != null && now.isAfter(voucher.getEndDate()))) {
            throw new AppException(ErrorCode.VOUCHER_EXPIRED);
        }
        if (voucher.getQuantity() < 1) {
            throw new AppException(ErrorCode.VOUCHER_OUT_OF_USES);
        }
        if (voucher.getMinimumApply() != null && subtotal.compareTo(voucher.getMinimumApply()) < 0) {
            throw new AppException(ErrorCode.VOUCHER_MINIMUM_NOT_REACHED);
        }
        // Mỗi member chỉ dùng 1 mã 1 lần (giữ quy tắc của checkUsedVoucher)
        requireNotUsed(voucherId, userId);

        return new VoucherDiscount(voucherId, voucher.getVoucherCode(), calculateDiscount(voucher, subtotal));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public VoucherDiscount applyForOrder(int voucherId, BigDecimal subtotal, Integer userId) {
        VoucherDiscount result = quoteDiscount(voucherId, subtotal, userId);
        // Kiểm tra lại lượt ngay trong câu UPDATE: 2 đơn cùng dùng lượt cuối thì chỉ 1 đơn thành công
        if (iVoucherRepository.consumeOne(voucherId) == 0) {
            throw new AppException(ErrorCode.VOUCHER_OUT_OF_USES);
        }
        // Câu UPDATE trên đã khoá dòng voucher, đơn khác dùng mã này phải chờ. Hỏi lại sau khi có khoá mới thấy đơn
        // vừa commit của chính khách này; lần hỏi trong quoteDiscount là lúc chưa khoá.
        requireNotUsed(voucherId, userId);
        return result;
    }

    private void requireNotUsed(int voucherId, Integer userId) {
        if (userId != null && voucherUsage.hasUsed(userId, voucherId)) {
            throw new AppException(ErrorCode.VOUCHER_USED);
        }
    }

    /**
     * "Percentage": giảm discountValue % tạm tính. "Fixed Amount": giảm đúng discountValue đồng.
     * Cả hai bị chặn bởi maxDiscount (nếu > 0) và không vượt quá tạm tính. Làm tròn xuống tới đồng.
     */
    static BigDecimal calculateDiscount(Voucher voucher, BigDecimal subtotal) {
        BigDecimal value = BigDecimal.valueOf(voucher.getDiscountValue());
        BigDecimal discount;
        if (TYPE_PERCENTAGE.equalsIgnoreCase(trim(voucher.getDiscountType()))) {
            discount = subtotal.multiply(value).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
        } else if (TYPE_FIXED_AMOUNT.equalsIgnoreCase(trim(voucher.getDiscountType()))) {
            discount = value;
        } else {
            throw new AppException(ErrorCode.VOUCHER_INVALID);
        }
        if (discount.signum() < 0) {
            throw new AppException(ErrorCode.VOUCHER_INVALID);
        }
        BigDecimal max = voucher.getMaxDiscount();
        if (max != null && max.signum() > 0) {
            discount = discount.min(max);
        }
        return discount.min(subtotal).setScale(0, RoundingMode.DOWN);
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
    // </editor-fold>


    /**
     *  Request from Client
     *
     */

    // <editor-fold default state="collapsed" desc="Create Voucher">
    @Override
    @Transactional
    public boolean createVoucher(VoucherRequest request) {
        Voucher voucher = new Voucher();

        //Nếu code bằng null thì tự tạo mã rồi add vào request để save
        if(!StringUtils.hasText(request.getCode())){
            String code;
            do {
                code = DataUtils.generateCode(10);
            } while (iVoucherRepository.existsByVoucherCode(code));
            request.setCode(code);
        }else {
            if(iVoucherRepository.existsByVoucherCode(request.getCode())){
                throw new AppException(ErrorCode.VOUCHER_CODE_EXIST);
            }
        }
        voucher.setVoucherCode(request.getCode());
        voucher.setDiscountType(request.getDiscountType());
        voucher.setDiscountValue(request.getDiscountValue());
        voucher.setCost(request.getCost());
        voucher.setQuantity(request.getQuantity());
        voucher.setMinimumApply(request.getMinimumApply());
        voucher.setMaxDiscount(request.getMaxDiscount());
        voucher.setActive(request.isActive());
        voucher.setPublic(request.isPublic());
        voucher.setStartDate(startOf(request.getStartDate()));
        voucher.setEndDate(endOf(request.getEndDate()));
        Instant now = Instant.now();
        voucher.setCreateAt(now);
        voucher.setUpdateAt(now);
        iVoucherRepository.save(voucher);
        return true;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Update Voucher">
    @Override
    @Transactional
    public boolean updateVoucher(int id, VoucherRequest request) {
        Voucher voucher = getVoucherById(id);
        boolean check = false;

        if(voucher != null){
            //Nếu code bằng null thì tự tạo mã rồi add vào request để save
            if(!StringUtils.hasText(request.getCode())){
                String code;
                do {
                    code = DataUtils.generateCode(10);
                } while (iVoucherRepository.existsByVoucherCode(code));
                request.setCode(code);
            }else {
                if(!request.getCode().equals(voucher.getVoucherCode()) && iVoucherRepository.existsByVoucherCode(request.getCode())){
                    throw new AppException(ErrorCode.VOUCHER_CODE_EXIST);
                }
            }
            voucher.setVoucherCode(request.getCode());
            voucher.setDiscountType(request.getDiscountType());
            voucher.setDiscountValue(request.getDiscountValue());
            voucher.setCost(request.getCost());
            voucher.setQuantity(request.getQuantity());
            voucher.setMinimumApply(request.getMinimumApply());
            voucher.setMaxDiscount(request.getMaxDiscount());
            voucher.setActive(request.isActive());
            voucher.setPublic(request.isPublic());
            voucher.setStartDate(startOf(request.getStartDate()));
            voucher.setEndDate(endOf(request.getEndDate()));
            Instant now = Instant.now();
            voucher.setUpdateAt(now);
            iVoucherRepository.save(voucher);
            check = true;
        }
        return check;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Set Active">
    @Override
    @Transactional
    public boolean setActive(int id, boolean status) {
        boolean check = false;
        Voucher voucher = getVoucherById(id);
        if(voucher != null){
            voucher.setActive(status);
            Instant now = Instant.now();
            voucher.setUpdateAt(now);
            iVoucherRepository.save(voucher);
            check = true;
        }
        return check;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Set Public">
    @Override
    @Transactional
    public boolean setPublic(int id, boolean status) {
        boolean check = false;
        Voucher voucher = getVoucherById(id);
        if(voucher != null){
            voucher.setPublic(status);
            Instant now = Instant.now();
            voucher.setUpdateAt(now);
            iVoucherRepository.save(voucher);
            check = true;
        }
        return check;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Delete Voucher">
    @Override
    @Transactional
    public void deleteVoucher(int id) {
        iVoucherRepository.deleteById(id);
    }// </editor-fold>



    /**
     *  Response from Client
     *
     */

    // <editor-fold default state="collapsed" desc="get Voucher By Id Response">
    @Override
    public VoucherResponse getVoucherByIdResponse(int id) {
        return voucherMapper.toResponse(getVoucherById(id));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="get Voucher By Code Response">
    @Override
    public VoucherResponse getVoucherByCodeResponse(String code) {
        return voucherMapper.toResponse(getVoucherByCode(code));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="Search Voucher By Name">
    @Override
    public List<VoucherResponse> searchVoucherByName(String name) {
        return voucherMapper.toResponseList(iVoucherRepository.searchByName(name));
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="get List Voucher Response All">
    @Override
    public List<VoucherResponse> getListVoucherResponseAll() {
        return voucherMapper.toResponseList(iVoucherRepository.findAll());
    }// </editor-fold>



    /** Admin chọn theo ngày Việt Nam: bắt đầu từ 0 giờ, dùng được hết ngày kết thúc. */
    private Instant startOf(LocalDate date) {
        return date == null ? null : date.atStartOfDay(ClockConfig.BUSINESS_ZONE).toInstant();
    }

    private Instant endOf(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay(ClockConfig.BUSINESS_ZONE).toInstant().minusSeconds(1);
    }
}
