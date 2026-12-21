package com.mart_clone.order_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

// Place order request, user and prices come from the server
public record CreateOrderRequest(
    @NotEmpty @Valid List<Item> items,
    Long shippingAddressId,
    @Valid Address shippingAddress) {

    public record Item(@NotNull Long productId, @NotNull @Min(1) @Max(99) Integer quantity) {
    }

    public record Address(@NotBlank String fullName, String phone, @NotBlank String addressLine1,
                          @NotBlank String city, String state, @NotBlank String zipCode, String country) {
    }
}
