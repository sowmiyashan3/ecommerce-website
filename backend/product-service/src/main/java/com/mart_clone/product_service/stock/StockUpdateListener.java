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

/**
 * Reads "order placed" messages from the stock-updates SQS queue and lowers the stock.
 *
 * The flow: order-service publishes ONE message to the SNS topic "order-placed".
 * SNS copies it into every queue subscribed to the topic (fan-out). This service owns the
 * stock-updates queue; the email Lambda owns another one. Each reader works at its own
 * pace and a failure in one never affects the other.
 *
 * Only runs when AWS_ENABLED=true and STOCK_UPDATES_QUEUE_URL is set. Locally (no AWS)
 * nothing is read and stock does not change.
 */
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

    /**
     * Long polling: waits up to 20 seconds for messages, so an idle queue costs almost
     * nothing. Runs again 1 second after each poll finishes.
     */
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
            // Only delete after it worked. If we crash before this line, SQS shows the message
            // again later; after 5 failed tries it moves to the dead-letter queue to inspect.
            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(message.receiptHandle())
                .build());
        } catch (Exception e) {
            log.error("Could not apply stock update from message {}", message.messageId(), e);
        }
    }

    /**
     * With "raw message delivery" (set in Terraform) the body IS the event. Without it SNS
     * wraps the event: {"Type": "Notification", "Message": "<event as a string>", ...}.
     * Handle both so a settings change can't break stock updates.
     */
    JsonNode unwrap(String body) throws Exception {
        JsonNode node = objectMapper.readTree(body);
        if ("Notification".equals(node.path("Type").asText()) && node.has("Message")) {
            return objectMapper.readTree(node.get("Message").asText());
        }
        return node;
    }
}
