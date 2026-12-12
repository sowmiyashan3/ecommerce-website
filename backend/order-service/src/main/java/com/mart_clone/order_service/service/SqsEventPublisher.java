package com.mart_clone.order_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.aws.enabled", havingValue = "true")
public class SqsEventPublisher implements EventPublisher {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper; // Spring's mapper already handles Java dates

    @Value("${app.aws.sqs.order-created-queue-url}")
    private String queueUrl;

    @Override
    public void publishOrderCreated(Object event) {
        try {
            SendMessageRequest.Builder request = SendMessageRequest.builder()
                .queueUrl(queueUrl)
                .messageBody(objectMapper.writeValueAsString(event));
            if (queueUrl.endsWith(".fifo")) {
                request.messageGroupId("order-events");
            }
            String id = sqsClient.sendMessage(request.build()).messageId();
            log.info("Published OrderCreated event {}", id);
        } catch (Exception e) {
            // The order is already saved; don't fail the user's checkout because of the queue.
            log.error("Failed to publish OrderCreated event", e);
        }
    }
}
