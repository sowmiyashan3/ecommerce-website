package com.mart_clone.chat_service.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Gets the user's own orders from order-service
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
