package com.mart_clone.payment_service.dto;

import java.math.BigDecimal;

public record PaymentDTO(Long id, Long orderId, String paymentMethod, String paymentStatus,
                         String transactionId, BigDecimal amount) {
}
