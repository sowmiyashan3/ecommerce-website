package com.mart_clone.product_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Admin request to create a product. The first image URL becomes the main image. */
public record CreateProductRequest(
    @NotBlank @Size(max = 255) String name,
    String description,
    String brand,
    @NotNull @DecimalMin("0.0") BigDecimal price,
    @DecimalMin("0.0") BigDecimal originalPrice,
    @NotBlank String sku,
    @NotNull Long categoryId,
    BigDecimal rating,
    @Min(0) Integer stockQuantity,
    List<@NotBlank @Size(max = 500) String> imageUrls) {
}
