package com.mart_clone.order_service.service;

/** Sends an event for other parts of the system (e.g. an email Lambda) to react to. */
public interface EventPublisher {
    void publishOrderCreated(Object event);
}
