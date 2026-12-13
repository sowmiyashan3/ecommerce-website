package com.mart_clone.chat_service.dto;

import java.math.BigDecimal;

/** A product card shown under a chatbot answer. Links to /product/{id} in the shop. */
public record ChatProduct(Long id, String name, BigDecimal price, BigDecimal originalPrice, String image,
                          String stock) {
}
