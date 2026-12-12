package com.mart_clone.payment_service.service;

import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.security.AuthenticatedUser;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.ApiException;
import com.mart_clone.payment_service.dto.OrderInfo;
import com.mart_clone.payment_service.dto.PaymentDTO;
import com.mart_clone.payment_service.dto.ProcessPaymentRequest;
import com.mart_clone.payment_service.event.PaymentCompletedEvent;
import com.mart_clone.payment_service.model.Payment;
import com.mart_clone.payment_service.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ServiceClient serviceClient;
    private final PaymentEventPublisher eventPublisher;

    @Transactional
    public PaymentDTO processPayment(ProcessPaymentRequest request) {
        AuthenticatedUser user = CurrentUser.get();

        // Ask order-service for the order (with the user's token, so it checks ownership).
        OrderInfo order = serviceClient.get("order", "/" + request.orderId(), OrderInfo.class);
        if (order == null) {
            throw ApiException.notFound("Order not found");
        }
        if (!"PENDING".equals(order.orderStatus())
            || paymentRepository.existsByOrderIdAndPaymentStatus(order.id(), Payment.PaymentStatus.COMPLETED)) {
            throw ApiException.conflict("This order is already paid or closed");
        }

        Payment.PaymentMethod method;
        try {
            method = Payment.PaymentMethod.valueOf(request.paymentMethod());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown payment method");
        }

        boolean success = simulateGateway(request);

        Payment payment = paymentRepository.save(Payment.builder()
            .orderId(order.id())
            .userId(user.userId())
            .paymentMethod(method)
            .amount(order.totalAmount())   // never trust an amount from the browser
            .transactionId(UUID.randomUUID().toString())
            .paymentStatus(success ? Payment.PaymentStatus.COMPLETED : Payment.PaymentStatus.FAILED)
            .build());

        // Tell order-service the result (service-to-service call with the internal key).
        serviceClient.postInternal("order", "/internal/" + order.id() + "/status",
            Map.of("status", success ? "PAID" : "PAYMENT_FAILED"), Void.class);

        eventPublisher.publish(new PaymentCompletedEvent(payment.getId(), order.id(), user.userId(), user.email(),
            payment.getAmount(), method.name(), payment.getPaymentStatus().name(), payment.getTransactionId(),
            LocalDateTime.now(), success ? null : "Payment was declined"));

        log.info("Payment {} for order {}: {}", payment.getId(), order.id(), payment.getPaymentStatus());
        return toDto(payment);
    }

    @Transactional(readOnly = true)
    public PaymentDTO getPaymentByOrderId(Long orderId) {
        // Checks the order belongs to the caller before showing its payment.
        serviceClient.get("order", "/" + orderId, OrderInfo.class);
        return paymentRepository.findFirstByOrderIdOrderByIdDesc(orderId)
            .map(this::toDto)
            .orElseThrow(() -> ApiException.notFound("Payment not found"));
    }

    /**
     * Stand-in for a real gateway (Stripe, Razorpay...). Declines card numbers ending
     * in 0000 so you can test the failure path. Replace before taking real money.
     */
    private boolean simulateGateway(ProcessPaymentRequest request) {
        String card = request.cardNumber() == null ? "" : request.cardNumber().replaceAll("\\s", "");
        return !card.endsWith("0000");
    }

    private PaymentDTO toDto(Payment p) {
        return new PaymentDTO(p.getId(), p.getOrderId(), p.getPaymentMethod().name(), p.getPaymentStatus().name(),
            p.getTransactionId(), p.getAmount());
    }
}
