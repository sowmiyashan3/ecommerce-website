package com.mart_clone.product_service.stock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

// Reads order placed messages from SQS and lowers stock
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnExpression("${app.aws.enabled:false} and '${app.aws.sqs.stock-updates-queue-url:}' != ''")
public class StockUpdateListener {

    private final SqsClient sqsClient;
    private final StockUpdateService stockUpdateService;
    private final ObjectMapper objectMapper;

    @Value("${app.aws.sqs.stock-updates-queue-url}")
    private String queueUrl;

    // Long poll the queue every second
    @Scheduled(fixedDelay = 1000)
    public void poll() {
        try {
            for (Message message : sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .maxNumberOfMessages(10)
                    .waitTimeSeconds(20)
                    .build()).messages()) {
                handle(message);
            }
        } catch (Exception e) {
            log.error("Could not read the stock-updates queue: {}", e.getMessage());
        }
    }

    void handle(Message message) {
        try {
            stockUpdateService.applyOrder(objectMapper.treeToValue(unwrap(message.body()), OrderPlacedEvent.class));
            // Delete only after it worked
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(message.receiptHandle())
                .build());
        } catch (Exception e) {
            log.error("Could not apply stock update from message {}", message.messageId(), e);
        }
    }

    // Handle both raw and SNS wrapped messages
    JsonNode unwrap(String body) throws Exception {
        JsonNode node = objectMapper.readTree(body);
        if ("Notification".equals(node.path("Type").asText()) && node.has("Message")) {
            return objectMapper.readTree(node.get("Message").asText());
        }
        return node;
    }
}
