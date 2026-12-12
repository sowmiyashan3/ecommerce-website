package com.mart_clone.order_service.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.time.Instant;
import java.util.Map;

/**
 * Keeps an audit trail of status changes in DynamoDB when AWS is enabled.
 * The order's CURRENT status always lives in MySQL (orders.status), so the app
 * also works without DynamoDB.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStatusHistory {

    private final ObjectProvider<DynamoDbClient> dynamoDb;

    @Value("${app.aws.dynamodb.order-status-table:OrderStatus}")
    private String tableName;

    public void record(Long orderId, Long userId, String status, String source) {
        DynamoDbClient client = dynamoDb.getIfAvailable();
        if (client == null) {
            return;
        }
        try {
            client.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(Map.of(
                    "orderId", AttributeValue.fromS("ORDER#" + orderId),
                    "eventTime", AttributeValue.fromS(Instant.now().toString()),
                    "status", AttributeValue.fromS(status),
                    "userId", AttributeValue.fromS("USER#" + userId),
                    "source", AttributeValue.fromS(source)))
                .build());
        } catch (Exception e) {
            log.error("Could not write status history for order {}", orderId, e);
        }
    }
}
