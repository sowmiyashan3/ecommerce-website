package com.mart_clone.payment_service.controller;

import com.mart_clone.common.web.MessageResponse;
import com.mart_clone.payment_service.dto.PaymentDTO;
import com.mart_clone.payment_service.dto.ProcessPaymentRequest;
import com.mart_clone.payment_service.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** Served under /api/payments. */
@RestController
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/process")
    public PaymentDTO processPayment(@Valid @RequestBody ProcessPaymentRequest request) {
        return paymentService.processPayment(request);
    }

    @GetMapping("/order/{orderId}")
    public PaymentDTO getPaymentByOrderId(@PathVariable Long orderId) {
        return paymentService.getPaymentByOrderId(orderId);
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Payment service is running");
    }
}
