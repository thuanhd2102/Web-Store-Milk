package com.n3.mebe.order.service.impl;

import com.n3.mebe.order.dto.request.PlaceOrderRequest;
import com.n3.mebe.order.service.IOrderService;
import com.n3.mebe.order.service.impl.VNPayCheckoutService.Status;
import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.dto.PendingPayment;
import com.n3.mebe.payment.dto.VNPayCallback;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.service.IPaymentService;
import com.n3.mebe.payment.service.VNPayService;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VNPayCheckoutServiceTest {

    private static final Map<String, String> PARAMS = Map.of("vnp_TxnRef", "REF1");
    private static final BigDecimal AMOUNT = new BigDecimal("150000");

    @Mock
    private VNPayService vnPayService;
    @Mock
    private IOrderService orderService;
    @Mock
    private IPaymentService paymentService;

    @InjectMocks
    private VNPayCheckoutService checkout;

    private final PlaceOrderRequest request = new PlaceOrderRequest();
    private final PendingPayment<PlaceOrderRequest> pending = new PendingPayment<>(request, AMOUNT, null);

    @Test
    void validPayment_createsOrderOnce() {
        givenCallback(AMOUNT, true);
        givenPending(pending);

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.CONFIRMED);
        verify(orderService).placeOrder(request, PaymentMethod.VNPAY, new GatewayPayment("REF1", "TXN1", AMOUNT));
        verify(vnPayService).removePending("REF1");
    }

    @Test
    void invalidSignature_touchesNothing() {
        when(vnPayService.verify(PARAMS)).thenReturn(Optional.empty());

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.INVALID_SIGNATURE);
        verifyNoInteractions(orderService, paymentService);
        verify(vnPayService, never()).findPending(any(), any());
    }

    @Test
    void amountDiffers_isRejected() {
        givenCallback(new BigDecimal("1000"), true);
        givenPending(pending);

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.INVALID_AMOUNT);
        verifyNoInteractions(orderService);
    }

    @Test
    void notPaid_createsNoOrder() {
        givenCallback(AMOUNT, false);
        givenPending(pending);

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.NOT_PAID);
        verifyNoInteractions(orderService);
    }

    @Test
    void repeatedCallback_isAlreadyConfirmed() {
        givenCallback(AMOUNT, true);
        when(paymentService.isRecorded("REF1")).thenReturn(true);

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.ALREADY_CONFIRMED);
        verifyNoInteractions(orderService);
    }

    @Test
    void expiredPending_isNotFound() {
        givenCallback(AMOUNT, true);
        when(vnPayService.findPending("REF1", PlaceOrderRequest.class)).thenReturn(Optional.empty());

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.NOT_FOUND);
    }

    @Test
    void lostRace_isAlreadyConfirmed_notFailure() {
        givenCallback(AMOUNT, true);
        givenPending(pending);
        when(paymentService.isRecorded("REF1")).thenReturn(false, true);
        when(orderService.placeOrder(any(), any(), any())).thenThrow(new DataIntegrityViolationException("unique"));

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.ALREADY_CONFIRMED);
        verify(vnPayService, never()).markFailed(any(), any(), any());
    }

    @Test
    void outOfStockAfterPaying_needsRefund_andIsNotRetried() {
        givenCallback(AMOUNT, true);
        givenPending(pending);
        when(orderService.placeOrder(any(), any(), any())).thenThrow(new AppException(ErrorCode.PRODUCT_QUANTITY_END));

        assertThat(checkout.confirm(PARAMS).status()).isEqualTo(Status.REFUND_REQUIRED);
        verify(vnPayService).markFailed("REF1", pending, ErrorCode.PRODUCT_QUANTITY_END.getMessage());

        givenPending(pending.failed("hết hàng"));
        assertThat(checkout.confirm(PARAMS)).isEqualTo(new VNPayCheckoutService.Result(Status.REFUND_REQUIRED, "hết hàng"));
        verify(orderService).placeOrder(any(), any(), any()); // chỉ 1 lần
    }

    @Test
    void temporaryDbError_keepsPendingSoIpnCanRetry() {
        givenCallback(AMOUNT, true);
        givenPending(pending);
        when(orderService.placeOrder(any(), any(), any())).thenThrow(new QueryTimeoutException("db"));

        assertThatThrownBy(() -> checkout.confirm(PARAMS)).isInstanceOf(QueryTimeoutException.class);
        verify(vnPayService, never()).removePending(any());
        verify(vnPayService, never()).markFailed(any(), any(), any());
    }

    private void givenCallback(BigDecimal amount, boolean paid) {
        when(vnPayService.verify(PARAMS)).thenReturn(Optional.of(
                new VNPayCallback("REF1", "TXN1", amount, paid, paid ? "00" : "24")));
    }

    private void givenPending(PendingPayment<PlaceOrderRequest> value) {
        when(vnPayService.findPending("REF1", PlaceOrderRequest.class)).thenReturn(Optional.of(value));
    }
}
