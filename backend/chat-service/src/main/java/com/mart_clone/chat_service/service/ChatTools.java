package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mart_clone.chat_service.catalog.CatalogProduct;
import com.mart_clone.chat_service.catalog.OrderLookupClient;
import com.mart_clone.chat_service.catalog.ProductCatalogClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The "tools" Claude may call while answering (Bedrock tool use).
 *
 * How tool use works:
 *  1. We send Claude the tool definitions below (name, description, JSON schema of the input).
 *  2. If Claude needs data, it replies with a "tool_use" block instead of a final answer,
 *     e.g. {"name": "searchProducts", "input": {"query": "yoga mat"}}.
 *  3. We run the matching Java code here and send the result back as a "tool_result".
 *  4. Claude then writes the answer using that real data.
 *
 * The descriptions matter: they are how Claude decides WHEN to call a tool.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatTools {

    public static final String SEARCH_PRODUCTS = "searchProducts";
    public static final String GET_ORDER_STATUS = "getOrderStatus";

    private final ProductCatalogClient catalog;
    private final OrderLookupClient orders;
    private final ObjectMapper objectMapper;

    /** What a tool call produced: JSON text for Claude, plus any products to show as cards. */
    public record Result(String content, boolean isError, List<CatalogProduct> products) {
    }

    public List<Map<String, Object>> definitions() {
        return List.of(
            Map.of(
                "name", SEARCH_PRODUCTS,
                "description", "Search the T-mart catalogue for products that are really for sale. "
                    + "Use it whenever the customer asks for a product, a recommendation, a price, or whether "
                    + "something is in stock, unless the products already listed in the system prompt answer it. "
                    + "Returns up to 8 products with id, name, price in rupees, rating, category and stock.",
                "input_schema", Map.of(
                    "type", "object",
                    "properties", Map.of(
                        "query", Map.of("type", "string",
                            "description", "Words to search in product names, brands and descriptions, e.g. \"running shoes\". "
                                + "Leave empty to list a whole category."),
                        "category", Map.of("type", "string",
                            "description", "Optional category name, e.g. Electronics, Clothing, Home, Sports, Toys, Beauty, Garden, Books."),
                        "maxPrice", Map.of("type", "number",
                            "description", "Optional highest price in rupees.")),
                    "required", List.of())),
            Map.of(
                "name", GET_ORDER_STATUS,
                "description", "Look up the signed-in customer's orders. With an orderId it returns that order; "
                    + "without one it returns their 5 most recent orders. Each order has its status "
                    + "(PENDING = waiting for payment, PAID, PAYMENT_FAILED or CANCELLED), total, date and items. "
                    + "Only works when the customer is signed in.",
                "input_schema", Map.of(
                    "type", "object",
                    "properties", Map.of(
                        "orderId", Map.of("type", "integer", "description", "The order number, e.g. 1042.")),
                    "required", List.of())));
    }

    /** Runs one tool call. Never throws: errors go back to Claude as an is_error result. */
    public Result run(String name, JsonNode input, Long userId) {
        try {
            return switch (name) {
                case SEARCH_PRODUCTS -> searchProducts(input);
                case GET_ORDER_STATUS -> getOrderStatus(input, userId);
                default -> error("Unknown tool " + name);
            };
        } catch (Exception e) {
            log.warn("Tool {} failed: {}", name, e.getMessage());
            if (OrderLookupClient.isNotFound(e)) {
                return error("No order with that number was found for this customer.");
            }
            return error("The " + name + " lookup is unavailable right now. Apologise and suggest trying again later.");
        }
    }

    private Result searchProducts(JsonNode input) {
        String query = text(input, "query");
        String category = text(input, "category");
        BigDecimal maxPrice = input.hasNonNull("maxPrice") && !input.get("maxPrice").asText().isBlank()
            ? new BigDecimal(input.get("maxPrice").asText()) : null; // some models send numbers as text
        List<CatalogProduct> found = catalog.search(query, category, maxPrice, 8);

        ObjectNode out = objectMapper.createObjectNode();
        ArrayNode list = out.putArray("products");
        for (CatalogProduct p : found) {
            ObjectNode n = list.addObject();
            n.put("id", p.id());
            n.put("name", p.name());
            n.put("brand", p.brand());
            n.put("category", p.category());
            n.put("priceRupees", p.price());
            if (p.originalPrice() != null) {
                n.put("originalPriceRupees", p.originalPrice());
            }
            n.put("rating", p.rating());
            n.put("stock", p.stockLabel());
            n.put("description", p.description());
            n.put("page", "/product/" + p.id());
        }
        if (found.isEmpty()) {
            out.put("note", "No matching products. Say so honestly and suggest a broader search or a category.");
        }
        return new Result(out.toString(), false, found);
    }

    private Result getOrderStatus(JsonNode input, Long userId) {
        if (userId == null) {
            return error("The customer is not signed in. Ask them to sign in, then you can look up their orders.");
        }
        ObjectNode out = objectMapper.createObjectNode();
        if (input.hasNonNull("orderId")) {
            out.set("order", summarize(orders.getOrder(input.get("orderId").asLong())));
        } else {
            ArrayNode list = out.putArray("recentOrders");
            JsonNode all = orders.getRecentOrders(userId);
            if (all != null) {
                for (int i = 0; i < Math.min(5, all.size()); i++) {
                    list.add(summarize(all.get(i)));
                }
            }
            if (list.isEmpty()) {
                out.put("note", "This customer has no orders yet.");
            }
        }
        return new Result(out.toString(), false, List.of());
    }

    /** Keep only what Claude needs (no address details). */
    private ObjectNode summarize(JsonNode order) {
        ObjectNode n = objectMapper.createObjectNode();
        n.put("orderId", order.path("id").asLong());
        n.put("status", order.path("orderStatus").asText());
        n.put("totalRupees", order.path("totalAmount").decimalValue());
        n.put("placedAt", order.path("createdAt").asText());
        ArrayNode items = n.putArray("items");
        List<String> names = new ArrayList<>();
        order.path("items").forEach(i -> names.add(i.path("quantity").asInt() + " x " + i.path("productName").asText()));
        names.forEach(items::add);
        return n;
    }

    private Result error(String message) {
        return new Result("{\"error\": " + quote(message) + "}", true, List.of());
    }

    private String quote(String s) {
        try {
            return objectMapper.writeValueAsString(s);
        } catch (Exception e) {
            return "\"error\"";
        }
    }

    private static String text(JsonNode input, String field) {
        return input != null && input.hasNonNull(field) ? input.get(field).asText() : null;
    }
}
