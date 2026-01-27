package com.mart_clone.payment_service.service;

import com.mart_clone.payment_service.dto.PaymentDTO;
import com.mart_clone.payment_service.dto.ProcessPaymentRequest;
import com.mart_clone.payment_service.event.PaymentCompletedEvent;
import com.mart_clone.payment_service.model.Payment;
import com.mart_clone.payment_service.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {
    
    private final PaymentRepository paymentRepository;
    private final SqsPublisherService sqsPublisherService;
    private final OrderStatusEventService orderStatusEventService;

    

    
    @Transactional
    public PaymentDTO processPayment(ProcessPaymentRequest request) {
        log.info("Processing payment for order {}", request.getOrderId());
        
        // Simulate payment processing
        String transactionId = UUID.randomUUID().toString();
        
        Payment payment = Payment.builder()
            .orderId(request.getOrderId())
            .paymentMethod(Payment.PaymentMethod.valueOf(request.getPaymentMethod()))
            .paymentStatus(Payment.PaymentStatus.PROCESSING)
            .amount(request.getAmount())
            .transactionId(transactionId)
            .build();
        
        payment = paymentRepository.save(payment);
        
        // Simulate payment gateway call
        boolean paymentSuccess = simulatePaymentGateway(request);
        
        if (paymentSuccess) {
            payment.setPaymentStatus(Payment.PaymentStatus.COMPLETED);
            log.info("Payment completed successfully for order {}", request.getOrderId());
            
            // 2️⃣ Write ORDER_PLACED to DynamoDB
            orderStatusEventService.writeStatus(
                    request.getOrderId(),
                    request.getUserId(),
                    "ORDER_PLACED"
            );
        } else {
            payment.setPaymentStatus(Payment.PaymentStatus.FAILED);
            log.error("Payment failed for order {}", request.getOrderId());
        }
        
        payment = paymentRepository.save(payment);
        
        // Publish payment completed event to SQS
        try {
            PaymentCompletedEvent event = buildPaymentCompletedEvent(payment, request);
            sqsPublisherService.publishPaymentCompletedEvent(event);
            log.info("Published payment completed event for order {}", request.getOrderId());
        } catch (Exception e) {
            log.error("Failed to publish payment completed event for order {}", 
                     request.getOrderId(), e);
            // Continue - don't fail the payment if event publishing fails
        }
        
        return convertToDTO(payment);
    }
    
    private PaymentCompletedEvent buildPaymentCompletedEvent(
            Payment payment, ProcessPaymentRequest request) {
        return PaymentCompletedEvent.builder()
            .paymentId(payment.getId())
            .orderId(payment.getOrderId())
            .userId(1L) // Fetch from order service
            .userEmail("user@example.com") // Fetch from user service
            .amount(payment.getAmount())
            .paymentMethod(payment.getPaymentMethod().name())
            .paymentStatus(payment.getPaymentStatus().name())
            .transactionId(payment.getTransactionId())
            .completedAt(LocalDateTime.now())
            .errorMessage(payment.getPaymentStatus() == Payment.PaymentStatus.FAILED 
                         ? "Payment processing failed" : null)
            .build();
    }
    
    public PaymentDTO getPaymentByOrderId(Long orderId) {
        return paymentRepository.findByOrderId(orderId)
            .map(this::convertToDTO)
            .orElseThrow(() -> new RuntimeException("Payment not found"));
    }
    
    private boolean simulatePaymentGateway(ProcessPaymentRequest request) {
        // Simulate payment processing - always success for now
        // In real scenario, integrate with actual payment gateway
        return true;
    }
    
    private PaymentDTO convertToDTO(Payment payment) {
        return PaymentDTO.builder()
            .id(payment.getId())
            .orderId(payment.getOrderId())
            .paymentMethod(payment.getPaymentMethod().name())
            .paymentStatus(payment.getPaymentStatus().name())
            .transactionId(payment.getTransactionId())
            .amount(payment.getAmount())
            .build();
    }
}