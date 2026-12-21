package com.mart_clone.product_service.stock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

// Only the order fields we need for stock
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPlacedEvent(Long orderId, List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(Long productId, Integer quantity) {
    }
}
