package com.mart_clone.payment_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentCompletedEvent(Long paymentId, Long orderId, Long userId, String userEmail, BigDecimal amount,
                                    String paymentMethod, String paymentStatus, String transactionId,
                                    LocalDateTime completedAt, String errorMessage) {
}
