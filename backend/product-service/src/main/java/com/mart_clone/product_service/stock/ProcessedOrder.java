package com.mart_clone.product_service.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Remembers which orders have already lowered the stock.
 *
 * SQS delivers every message AT LEAST once, so the same "order placed" message can arrive
 * twice. Without this table the stock would go down twice for one order.
 */
@Entity
@Table(name = "stock_processed_orders")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedOrder {

    @Id
    private Long orderId;

    @Column(nullable = false)
    private Instant processedAt;
}
