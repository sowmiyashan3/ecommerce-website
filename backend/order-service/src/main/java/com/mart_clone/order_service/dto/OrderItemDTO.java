package com.mart_clone.order_service.dto;

import java.math.BigDecimal;

public record OrderItemDTO(Long id, Long productId, String productName, String productImage,
                           Integer quantity, BigDecimal price) {
}
