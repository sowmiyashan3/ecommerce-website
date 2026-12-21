package com.mart_clone.product_service.stock;

import com.mart_clone.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

// Lower stock for an order, only once
@Slf4j
@Service
@RequiredArgsConstructor
public class StockUpdateService {

    private final ProductRepository productRepository;
    private final ProcessedOrderRepository processedOrders;

    // Returns false if this order was already done
    @Transactional
    public boolean applyOrder(OrderPlacedEvent event) {
        if (event.orderId() == null || event.items() == null) {
            throw new IllegalArgumentException("Order event without orderId or items");
        }
        if (processedOrders.existsById(event.orderId())) {
            log.info("Order {} already lowered the stock, skipping duplicate message", event.orderId());
            return false;
        }
        for (OrderPlacedEvent.Item item : event.items()) {
            if (item.productId() == null || item.quantity() == null || item.quantity() <= 0) {
                continue;
            }
            int updated = productRepository.decreaseStock(item.productId(), item.quantity());
            if (updated == 0) {
                log.warn("Order {}: product {} not found or has no stock count", event.orderId(), item.productId());
            }
        }
        // Same transaction as the stock update
        processedOrders.save(new ProcessedOrder(event.orderId(), Instant.now()));
        log.info("Lowered stock for order {} ({} lines)", event.orderId(), event.items().size());
        return true;
    }
}
