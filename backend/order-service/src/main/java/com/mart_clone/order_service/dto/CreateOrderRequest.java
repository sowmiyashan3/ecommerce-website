package com.mart_clone.order_service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * What the frontend sends to place an order. There is deliberately no userId and
 * no price: the user comes from the token and prices come from product-service (issue 12).
 * Give either a saved shippingAddressId or a shippingAddress.
 */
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
