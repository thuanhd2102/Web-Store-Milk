package com.n3.mebe.voucher.service.impl;

import org.mockito.ArgumentCaptor;
import java.time.LocalDate;
import com.n3.mebe.voucher.dto.request.VoucherRequest;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.voucher.entity.Voucher;
import com.n3.mebe.voucher.mapper.VoucherMapper;
import com.n3.mebe.voucher.repository.IVoucherRepository;
import com.n3.mebe.voucher.service.VoucherDiscount;
import com.n3.mebe.voucher.service.VoucherUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VoucherServiceTest {

    private static final int VOUCHER_ID = 7;
    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");

    @Mock
    private IVoucherRepository voucherRepository;
    @Mock
    private VoucherUsage voucherUsage;
    @Mock
    private VoucherMapper voucherMapper;

    private VoucherService voucherService;

    @BeforeEach
    void setUp() {
        voucherService = new VoucherService(voucherRepository, voucherUsage, voucherMapper,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /** Admin chọn 01/12 - 19/12: dùng được từ 0 giờ ngày 1 tới hết ngày 19, giờ Việt Nam. */
    @Test
    void validity_coversWholeVietnameseDays() {
        VoucherRequest request = new VoucherRequest();
        request.setCode("TET");
        request.setStartDate(LocalDate.of(2026, 12, 1));
        request.setEndDate(LocalDate.of(2026, 12, 19));

        voucherService.createVoucher(request);

        ArgumentCaptor<Voucher> saved = ArgumentCaptor.forClass(Voucher.class);
        verify(voucherRepository).save(saved.capture());
        assertThat(saved.getValue().getStartDate()).isEqualTo("2026-11-30T17:00:00Z");
        assertThat(saved.getValue().getEndDate()).isEqualTo("2026-12-19T16:59:59Z");
    }

    @Test
    void percentage_isCappedByMaxDiscount() {
        // 10% của 2.000.000 = 200.000, nhưng tối đa 100.000
        givenVoucher(voucher("Percentage", 10, "500000", "100000"));

        VoucherDiscount result = voucherService.quoteDiscount(VOUCHER_ID, money("2000000"), null);

        assertThat(result.discount()).isEqualByComparingTo("100000");
    }

    @Test
    void percentage_belowCap_roundsDownToWholeDong() {
        givenVoucher(voucher("Percentage", 10, null, null));

        VoucherDiscount result = voucherService.quoteDiscount(VOUCHER_ID, money("123459"), null);

        assertThat(result.discount()).isEqualByComparingTo("12345");
    }

    @Test
    void fixedAmount_neverExceedsSubtotal() {
        givenVoucher(voucher("Fixed Amount", 50000, null, null));

        VoucherDiscount result = voucherService.quoteDiscount(VOUCHER_ID, money("30000"), null);

        assertThat(result.discount()).isEqualByComparingTo("30000");
    }

    @Test
    void expired_isRejected() {
        Voucher v = voucher("Percentage", 10, null, null);
        v.setEndDate(NOW.minus(1, ChronoUnit.DAYS));
        givenVoucher(v);

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_EXPIRED);
    }

    @Test
    void notStartedYet_isRejected() {
        Voucher v = voucher("Percentage", 10, null, null);
        v.setStartDate(NOW.plus(1, ChronoUnit.DAYS));
        givenVoucher(v);

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_EXPIRED);
    }

    @Test
    void noUsesLeft_isRejected() {
        Voucher v = voucher("Percentage", 10, null, null);
        v.setQuantity(0);
        givenVoucher(v);

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_OUT_OF_USES);
    }

    @Test
    void belowMinimum_isRejected() {
        givenVoucher(voucher("Percentage", 10, "500000", null));

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("499999"), null),
                ErrorCode.VOUCHER_MINIMUM_NOT_REACHED);
    }

    @Test
    void inactive_isRejected() {
        Voucher v = voucher("Percentage", 10, null, null);
        v.setActive(false);
        givenVoucher(v);

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_INACTIVE);
    }

    @Test
    void alreadyUsedByMember_isRejected() {
        givenVoucher(voucher("Percentage", 10, null, null));
        when(voucherUsage.hasUsed(5, VOUCHER_ID)).thenReturn(true);

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), 5), ErrorCode.VOUCHER_USED);
    }

    @Test
    void unknownType_isRejected() {
        givenVoucher(voucher("Buy1Get1", 10, null, null));

        assertError(() -> voucherService.quoteDiscount(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_INVALID);
    }

    @Test
    void applyForOrder_consumesOneUse() {
        givenVoucher(voucher("Percentage", 10, null, null));
        when(voucherRepository.consumeOne(VOUCHER_ID)).thenReturn(1);

        VoucherDiscount result = voucherService.applyForOrder(VOUCHER_ID, money("100000"), null);

        assertThat(result.discount()).isEqualByComparingTo("10000");
        verify(voucherRepository).consumeOne(VOUCHER_ID);
    }

    @Test
    void applyForOrder_lastUseTakenConcurrently_isRejected() {
        givenVoucher(voucher("Percentage", 10, null, null));
        when(voucherRepository.consumeOne(VOUCHER_ID)).thenReturn(0);

        assertError(() -> voucherService.applyForOrder(VOUCHER_ID, money("100000"), null),
                ErrorCode.VOUCHER_OUT_OF_USES);
    }

    /** Đơn khác của cùng khách commit xen giữa: lần hỏi đầu chưa thấy, hỏi lại sau khi khoá thì thấy. */
    @Test
    void applyForOrder_usedByParallelOrderOfSameMember_isRejected() {
        givenVoucher(voucher("Percentage", 10, null, null));
        when(voucherRepository.consumeOne(VOUCHER_ID)).thenReturn(1);
        when(voucherUsage.hasUsed(5, VOUCHER_ID)).thenReturn(false, true);

        assertError(() -> voucherService.applyForOrder(VOUCHER_ID, money("100000"), 5), ErrorCode.VOUCHER_USED);
    }

    @Test
    void invalidVoucher_neverConsumesAUse() {
        Voucher v = voucher("Percentage", 10, null, null);
        v.setActive(false);
        givenVoucher(v);

        assertError(() -> voucherService.applyForOrder(VOUCHER_ID, money("100000"), null), ErrorCode.VOUCHER_INACTIVE);
        verify(voucherRepository, never()).consumeOne(anyInt());
    }

    private void givenVoucher(Voucher voucher) {
        when(voucherRepository.findById(VOUCHER_ID)).thenReturn(Optional.of(voucher));
    }

    private static Voucher voucher(String type, int value, String minimumApply, String maxDiscount) {
        Voucher v = new Voucher();
        v.setVoucherId(VOUCHER_ID);
        v.setVoucherCode("CODE");
        v.setDiscountType(type);
        v.setDiscountValue(value);
        v.setQuantity(10);
        v.setActive(true);
        v.setMinimumApply(minimumApply == null ? null : money(minimumApply));
        v.setMaxDiscount(maxDiscount == null ? null : money(maxDiscount));
        v.setStartDate(NOW.minus(1, ChronoUnit.DAYS));
        v.setEndDate(NOW.plus(1, ChronoUnit.DAYS));
        return v;
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(code);
    }
}
