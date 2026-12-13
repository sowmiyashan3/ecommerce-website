package com.mart_clone.order_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.MessageAttributeValue;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import java.util.Map;

/**
 * Publishes "order placed" to an SNS topic.
 *
 * SNS vs SQS in one sentence: a queue has ONE reader, a topic copies each message to MANY
 * subscribers. order-service publishes once and doesn't need to know who listens; today
 * the subscribers are an email queue (order confirmation) and a stock-updates queue
 * (product-service). Adding a third, e.g. analytics, needs no change here.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnExpression("${app.aws.enabled:false} and '${app.aws.sns.order-placed-topic-arn:}' != ''")
public class SnsEventPublisher implements EventPublisher {

    private final SnsClient snsClient;
    private final ObjectMapper objectMapper;

    @Value("${app.aws.sns.order-placed-topic-arn}")
    private String topicArn;

    @Override
    public void publishOrderCreated(Object event) {
        try {
            PublishRequest.Builder request = PublishRequest.builder()
                .topicArn(topicArn)
                .subject("Order placed")
                .message(objectMapper.writeValueAsString(event))
                // Subscribers can filter on this without reading the body.
                .messageAttributes(Map.of("eventType", MessageAttributeValue.builder()
                    .dataType("String").stringValue("OrderPlaced").build()));
            if (topicArn.endsWith(".fifo")) {
                request.messageGroupId("order-events");
            }
            String id = snsClient.publish(request.build()).messageId();
            log.info("Published OrderPlaced event {} to SNS", id);
        } catch (Exception e) {
            // The order is already saved; don't fail the user's checkout because of SNS.
            log.error("Failed to publish OrderPlaced event to SNS", e);
        }
    }
}
