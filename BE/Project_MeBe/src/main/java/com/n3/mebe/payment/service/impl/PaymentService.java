package com.n3.mebe.payment.service.impl;

import com.n3.mebe.payment.dto.GatewayPayment;
import com.n3.mebe.payment.entity.Payment;
import com.n3.mebe.payment.entity.PaymentMethod;
import com.n3.mebe.payment.entity.PaymentStatus;
import com.n3.mebe.payment.repository.IPaymentRepository;
import com.n3.mebe.payment.service.IPaymentService;
import com.n3.mebe.shared.util.DataUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PaymentService implements IPaymentService {

    private final IPaymentRepository paymentRepository;

    @Override
    @Transactional
    public void savePayment(int orderId, BigDecimal amount, PaymentMethod method, GatewayPayment gatewayPayment) {
        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setAmount(amount);
        payment.setPaymentType(method);
        Instant now = Instant.now();
        payment.setCreateAt(now);
        payment.setUpdateAt(now);
        if (method.isOnline()) {
            payment.setPaymentStatus(PaymentStatus.PAID);
            payment.setTransactionReference(gatewayPayment.transactionNo());
            payment.setGatewayTxnRef(gatewayPayment.txnRef());
        } else {
            payment.setPaymentStatus(PaymentStatus.UNPAID);
            payment.setTransactionReference(DataUtils.generateTempPwd(8));
        }
        paymentRepository.save(payment);
    }

    @Override
    @Transactional
    public void setStatus(int orderId, PaymentStatus status) {
        Instant now = Instant.now();
        for (Payment payment : paymentRepository.findByOrderId(orderId)) {
            payment.setPaymentStatus(status);
            payment.setUpdateAt(now);
        }
    }

    @Override
    public boolean isRecorded(String gatewayTxnRef) {
        return paymentRepository.existsByGatewayTxnRef(gatewayTxnRef);
    }
}
