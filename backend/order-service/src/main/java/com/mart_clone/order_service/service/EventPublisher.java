package com.mart_clone.order_service.service;

// Publishes the order placed event (SNS, SQS or just logs)
public interface EventPublisher {
    void publishOrderCreated(Object event);
}
