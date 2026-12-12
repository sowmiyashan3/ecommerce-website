package com.mart_clone.order_service.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderCreatedEvent(Long orderId, Long userId, String userEmail, BigDecimal totalAmount,
                                LocalDateTime createdAt, List<Item> items) {

    public record Item(Long productId, String productName, Integer quantity, BigDecimal price) {
    }
}
