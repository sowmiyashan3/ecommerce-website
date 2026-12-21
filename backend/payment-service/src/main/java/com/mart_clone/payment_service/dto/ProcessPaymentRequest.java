package com.mart_clone.payment_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

// No amount or userId here, card details are never saved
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
