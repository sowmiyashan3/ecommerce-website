package com.mart_clone.product_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddImageRequest(@NotBlank @Size(max = 500) String imageUrl, boolean primary) {
}
