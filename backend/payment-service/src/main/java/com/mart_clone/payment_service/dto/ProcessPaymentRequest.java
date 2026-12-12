package com.mart_clone.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * There is no amount or userId here on purpose: the amount comes from the order and
 * the user from the token (issue 12). Card details are only used by the (simulated)
 * gateway and are never stored or logged.
 */
public record ProcessPaymentRequest(
    @NotNull Long orderId,
    @NotBlank String paymentMethod,
    String cardNumber,
    String cardName,
    String expiryDate,
    String cvv) {

    @Override
    public String toString() {
        return "ProcessPaymentRequest[orderId=" + orderId + ", paymentMethod=" + paymentMethod + "]";
    }
}
