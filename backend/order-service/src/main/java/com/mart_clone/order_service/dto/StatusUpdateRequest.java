package com.mart_clone.order_service.dto;

import jakarta.validation.constraints.NotBlank;

/** Sent by payment-service to /internal/{orderId}/status. */
public record StatusUpdateRequest(@NotBlank String status) {
}
