package com.mart_clone.payment_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.regions.Region;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderStatusEventService {

    private final DynamoDbClient dynamoDbClient = DynamoDbClient.builder()
        .region(Region.US_EAST_1)
        .build();

    @Value("${aws.dynamodb.order-status-table}")
    private String tableName;

    /**
     * Write an order status event to DynamoDB
     *
     * @param orderId Order ID
     * @param userId  User ID
     * @param status  Status to write (e.g., INITIATING_PAYMENT, ORDER_PLACED)
     */
    public void writeStatus(Long orderId, Long userId, String status) {

        Map<String, AttributeValue> item = Map.of(
                "orderId", AttributeValue.fromS("ORDER#" + orderId),
                "eventTime", AttributeValue.fromS(Instant.now().toString()),
                "status", AttributeValue.fromS(status),
                "userId", AttributeValue.fromS("USER#" + userId),
                "source", AttributeValue.fromS("payment-service")
        );

        PutItemRequest request = PutItemRequest.builder()
                .tableName(tableName)
                .item(item)
                .build();

        dynamoDbClient.putItem(request);
    }
}
