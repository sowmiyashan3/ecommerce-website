package com.mart_clone.product_service.stock;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * The part of order-service's OrderCreatedEvent that stock updates need.
 * Other fields in the message (email, total, ...) are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPlacedEvent(Long orderId, List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(Long productId, Integer quantity) {
    }
}
