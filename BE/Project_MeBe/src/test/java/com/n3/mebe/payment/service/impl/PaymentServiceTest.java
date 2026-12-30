package com.n3.mebe.payment.service.impl;

import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.entity.Payment;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;
import com.n3.mebe.payment.repository.IPaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private IPaymentRepository paymentRepository;

    @InjectMocks
    private PaymentService paymentService;

    @Test
    void savePayment_cod_isUnpaidWithGeneratedReference() {
        paymentService.savePayment(5, new BigDecimal("150000"), PaymentMethod.COD, null);

        Payment saved = capturePayment();
        assertThat(saved.getPaymentStatus()).isEqualTo(PaymentStatus.UNPAID);
        assertThat(saved.getTransactionReference()).hasSize(8);
        assertThat(saved.getOrderId()).isEqualTo(5);
        assertThat(saved.getAmount()).isEqualByComparingTo("150000");
    }

    @Test
    void savePayment_vnpay_isPaidAndKeepsTransactionReference() {
        paymentService.savePayment(5, new BigDecimal("150000"), PaymentMethod.VNPAY, new GatewayPayment("REF-1", "TXN-123", new BigDecimal("150000")));

        Payment saved = capturePayment();
        assertThat(saved.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(saved.getTransactionReference()).isEqualTo("TXN-123");
        assertThat(saved.getGatewayTxnRef()).isEqualTo("REF-1");
    }

    private Payment capturePayment() {
        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(captor.capture());
        return captor.getValue();
    }
}
