package com.mart_clone.order_service.service;

/**
 * Announces "an order was placed" to the rest of the system. Which class is used:
 * <ul>
 *   <li>{@link SnsEventPublisher}: AWS_ENABLED=true and ORDER_PLACED_TOPIC_ARN set (recommended).
 *       SNS copies the event to every subscriber: the confirmation email and the stock update.</li>
 *   <li>{@link SqsEventPublisher}: AWS_ENABLED=true without a topic. Sends to one queue only.</li>
 *   <li>{@link LoggingEventPublisher}: locally, AWS_ENABLED=false. Only logs the event.</li>
 * </ul>
 */
public interface EventPublisher {
    void publishOrderCreated(Object event);
}
