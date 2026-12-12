package com.mart_clone.payment_service.dto;

import java.math.BigDecimal;

/** The fields we need from order-service's OrderDTO. */
public record OrderInfo(Long id, Long userId, String orderStatus, BigDecimal totalAmount) {
}
