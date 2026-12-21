package com.mart_clone.product_service.dto;

import java.math.BigDecimal;
import java.util.List;

/** What the API returns for a product. */
public record ProductDTO(Long id, String name, String description, String brand, BigDecimal price,
                         BigDecimal originalPrice, String sku, String category, Long categoryId, Boolean isActive,
                         BigDecimal rating, Integer reviewCount, List<String> imageUrls, String primaryImage,
                         Integer stockQuantity) {
}
