package com.mart_clone.chat_service.dto;

import java.math.BigDecimal;

// Product card shown under a chat answer
public record ChatProduct(Long id, String name, BigDecimal price, BigDecimal originalPrice, String image,
                          String stock) {
}
