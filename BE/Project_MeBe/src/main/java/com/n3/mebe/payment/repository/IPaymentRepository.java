package com.n3.mebe.payment.repository;

import com.n3.mebe.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IPaymentRepository extends JpaRepository<Payment, Integer> {

    List<Payment> findByOrderId(int orderId);

    boolean existsByGatewayTxnRef(String gatewayTxnRef);

}
