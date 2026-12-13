package com.mart_clone.chat_service.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Reads the customer's orders from order-service. ServiceClient forwards the customer's
 * own login token, so order-service only ever returns THEIR orders: the chatbot cannot
 * be talked into showing someone else's order.
 */
@Component
@RequiredArgsConstructor
public class OrderLookupClient {

    private final ServiceClient serviceClient;

    public JsonNode getOrder(long orderId) {
        return serviceClient.get("order", "/" + orderId, JsonNode.class);
    }

    public JsonNode getRecentOrders(long userId) {
        return serviceClient.get("order", "/user/" + userId, JsonNode.class);
    }

    public static boolean isNotFound(Exception e) {
        return e instanceof ApiException api && api.getStatus().value() == 404;
    }
}
