package com.mart_clone.order_service.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Used locally (AWS_ENABLED=false): just logs the event. */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.aws.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    @Override
    public void publishOrderCreated(Object event) {
        log.info("[local] OrderCreated event: {}", event);
    }
}
