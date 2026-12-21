package com.mart_clone.product_service.stock;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

// Orders already applied, so duplicates don't lower stock twice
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
