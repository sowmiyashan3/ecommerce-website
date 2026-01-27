package com.mart_clone.order_service.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderStatusEventService {

    private final DynamoDbClient dynamoDbClient;

    private static final String TABLE_NAME = "OrderStatus";

    public void writeStatus(Long orderId, Long userId, String status, String source) {

        Map<String, AttributeValue> item = Map.of(
                "orderId", AttributeValue.fromS("ORDER#" + orderId),
                "eventTime", AttributeValue.fromS(Instant.now().toString()),
                "status", AttributeValue.fromS(status),
                "userId", AttributeValue.fromS("USER#" + userId),
                "source", AttributeValue.fromS(source)
        );

        dynamoDbClient.putItem(
                PutItemRequest.builder()
                        .tableName(TABLE_NAME)
                        .item(item)
                        .build()
        );
    }

    public String getLatestStatus(Long orderId) {

        QueryRequest query = QueryRequest.builder()
                .tableName(TABLE_NAME)
                .keyConditionExpression("orderId = :oid")
                .expressionAttributeValues(Map.of(
                        ":oid", AttributeValue.fromS("ORDER#" + orderId)
                ))
                .scanIndexForward(false)
                .limit(1)
                .build();

        QueryResponse response = dynamoDbClient.query(query);

        if (response.items().isEmpty()) {
            return "UNKNOWN";
        }

        return response.items().get(0).get("status").s();
    }
}
