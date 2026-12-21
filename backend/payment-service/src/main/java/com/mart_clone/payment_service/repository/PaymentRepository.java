package com.mart_clone.payment_service.repository;

import com.mart_clone.payment_service.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findFirstByOrderIdOrderByIdDesc(Long orderId);

    boolean existsByOrderIdAndPaymentStatus(Long orderId, Payment.PaymentStatus status);
}