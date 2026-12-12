package com.mart_clone.order_service.dto;

import com.mart_clone.order_service.model.ShippingAddress;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderDTO(Long id, Long userId, String orderStatus, BigDecimal totalAmount, LocalDateTime createdAt,
                       List<OrderItemDTO> items, ShippingAddress shippingAddress) {
}
