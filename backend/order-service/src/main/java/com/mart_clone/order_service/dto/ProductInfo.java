package com.mart_clone.order_service.dto;

import java.math.BigDecimal;

/** The fields we need from product-service's ProductDTO. */
public record ProductInfo(Long id, String name, BigDecimal price, Boolean isActive, String primaryImage,
                          Integer stockQuantity) {
}
