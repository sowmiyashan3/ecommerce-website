package com.mart_clone.payment_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

/** Sends PaymentCompleted to SQS when AWS is enabled; otherwise just logs it. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentEventPublisher {

    private final ObjectProvider<SqsClient> sqsClient;
    private final ObjectMapper objectMapper;

    @Value("${app.aws.sqs.payment-completed-queue-url:}")
    private String queueUrl;

    public void publish(Object event) {
        SqsClient client = sqsClient.getIfAvailable();
        if (client == null || queueUrl.isBlank()) {
            log.info("[local] PaymentCompleted event: {}", event);
            return;
        }
        try {
            SendMessageRequest.Builder request = SendMessageRequest.builder()
                .queueUrl(queueUrl)
                .messageBody(objectMapper.writeValueAsString(event));
            if (queueUrl.endsWith(".fifo")) {
                request.messageGroupId("payment-events");
            }
            log.info("Published PaymentCompleted event {}", client.sendMessage(request.build()).messageId());
        } catch (Exception e) {
            log.error("Failed to publish PaymentCompleted event", e);
        }
    }
}
