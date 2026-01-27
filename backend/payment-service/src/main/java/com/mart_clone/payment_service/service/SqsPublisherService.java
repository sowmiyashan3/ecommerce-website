package com.mart_clone.payment_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

@Service
@RequiredArgsConstructor
@Slf4j
public class SqsPublisherService {

    private final SqsClient sqsClient;

    @Value("${aws.sqs.payment-completed-queue-url}")
    private String paymentCompletedQueueUrl;

    public void publishPaymentCompletedEvent(Object event) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());
            
            String messageBody = mapper.writeValueAsString(event);
            
            SendMessageRequest request = SendMessageRequest.builder()
                    .queueUrl(paymentCompletedQueueUrl)
                    .messageBody(messageBody)
                    .messageGroupId("payment-events")
                    .build();

            SendMessageResponse response = sqsClient.sendMessage(request);
            
            log.info("Published payment completed event to SQS. MessageId: {}", 
                    response.messageId());
            
        } catch (Exception e) {
            log.error("Failed to publish payment completed event to SQS", e);
            throw new RuntimeException("Failed to publish event", e);
        }
    }
}