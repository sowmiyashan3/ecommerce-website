package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.chat_service.catalog.CatalogProduct;
import com.mart_clone.chat_service.catalog.ProductCatalogClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Talks to Claude on Amazon Bedrock. Two things make the answers use the REAL catalogue:
 *
 *  1. Retrieval: before asking Claude, we search product-service for products matching the
 *     customer's words and list them in the system prompt.
 *  2. Tool use: Claude can also call searchProducts / getOrderStatus (see {@link ChatTools})
 *     whenever it needs more data. We run the tool, send the result back, and loop until
 *     Claude gives a final answer (at most {@value #MAX_TOOL_ROUNDS} rounds).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BedrockService {

    static final int MAX_TOOL_ROUNDS = 5;
    private static final int MAX_PRODUCT_CARDS = 4;
    private static final Duration CATEGORY_CACHE_TIME = Duration.ofMinutes(5);

    private final BedrockRuntimeClient bedrockClient;
    private final ObjectMapper objectMapper;
    private final ProductCatalogClient catalog;
    private final ChatTools tools;

    @Value("${app.bedrock.model-id}")
    private String modelId;

    @Value("${app.bedrock.max-tokens:4096}")
    private int maxTokens;

    /** Optional. Newer Claude models reject temperature, so it is only sent when you set it. */
    @Value("${app.bedrock.temperature:}")
    private String temperature;

    /** Optional: low, medium or high. Only for models that support "effort"; leave empty otherwise. */
    @Value("${app.bedrock.effort:}")
    private String effort;

    private volatile List<String> cachedCategories = List.of();
    private volatile Instant categoriesLoadedAt = Instant.EPOCH;

    /** Claude's answer plus the products it talked about (shown as cards in the chat window). */
    public record Reply(String text, List<CatalogProduct> products) {
    }

    public Reply generateResponse(String userMessage, List<Map<String, String>> conversationHistory, Long userId) {
        try {
            List<CatalogProduct> retrieved = catalog.findRelevant(userMessage, 6);
            List<CatalogProduct> seen = new ArrayList<>(retrieved);
            String systemPrompt = buildSystemPrompt(retrieved, userId != null);
            List<Map<String, Object>> messages = buildMessages(userMessage, conversationHistory);

            for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
                JsonNode response = invoke(systemPrompt, messages);
                String stopReason = response.path("stop_reason").asText();
                JsonNode content = response.path("content");

                if ("refusal".equals(stopReason)) {
                    return new Reply("Sorry, I can't help with that. Is there something in the shop I can help you find?", List.of());
                }

                if ("tool_use".equals(stopReason)) {
                    // Claude asked for data. Keep its message EXACTLY as it was (it can include
                    // thinking blocks that must come back unchanged), then answer every tool call
                    // in ONE user message.
                    messages.add(Map.of("role", "assistant", "content", content));
                    List<Map<String, Object>> results = new ArrayList<>();
                    for (JsonNode block : content) {
                        if (!"tool_use".equals(block.path("type").asText())) {
                            continue;
                        }
                        String name = block.path("name").asText();
                        log.info("Claude called tool {} with {}", name, block.path("input"));
                        ChatTools.Result result = tools.run(name, block.path("input"), userId);
                        seen.addAll(result.products());
                        Map<String, Object> toolResult = new LinkedHashMap<>();
                        toolResult.put("type", "tool_result");
                        toolResult.put("tool_use_id", block.path("id").asText());
                        toolResult.put("content", result.content());
                        if (result.isError()) {
                            toolResult.put("is_error", true);
                        }
                        results.add(toolResult);
                    }
                    messages.add(Map.of("role", "user", "content", results));
                    continue;
                }

                String text = textOf(content);
                if (text.isBlank()) {
                    return new Reply("I apologize, but I couldn't generate a response. Please try again.", List.of());
                }
                return new Reply(text, mentioned(text, seen));
            }
            log.warn("Gave up after {} tool rounds", MAX_TOOL_ROUNDS);
            return new Reply("Sorry, that took too many steps. Could you ask in a simpler way?", List.of());

        } catch (Exception e) {
            log.error("Error calling Bedrock API", e);
            return new Reply("I'm experiencing technical difficulties. Please try again in a moment.", List.of());
        }
    }

    private JsonNode invoke(String systemPrompt, List<Map<String, Object>> messages) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("anthropic_version", "bedrock-2023-05-31");
        body.put("max_tokens", maxTokens);
        body.put("system", systemPrompt);
        body.put("tools", tools.definitions());
        body.put("messages", messages);
        if (!temperature.isBlank()) {
            body.put("temperature", Double.parseDouble(temperature));
        }
        if (!effort.isBlank()) {
            body.put("output_config", Map.of("effort", effort));
        }

        String json = objectMapper.writeValueAsString(body);
        log.debug("Bedrock request: {}", json);
        String responseBody = bedrockClient.invokeModel(InvokeModelRequest.builder()
                .modelId(modelId)
                .body(SdkBytes.fromUtf8String(json))
                .build())
            .body().asUtf8String();
        log.debug("Bedrock response: {}", responseBody);
        return objectMapper.readTree(responseBody);
    }

    /** The answer can have several blocks (thinking, text, ...). Join the text ones. */
    private static String textOf(JsonNode content) {
        StringBuilder text = new StringBuilder();
        for (JsonNode block : content) {
            if ("text".equals(block.path("type").asText())) {
                text.append(block.path("text").asText());
            }
        }
        return text.toString().trim();
    }

    /** Products whose name appears in Claude's answer, so the chat can show them as clickable cards. */
    private static List<CatalogProduct> mentioned(String answer, List<CatalogProduct> candidates) {
        String lower = answer.toLowerCase(Locale.ROOT);
        Map<Long, CatalogProduct> unique = new LinkedHashMap<>();
        for (CatalogProduct p : candidates) {
            if (p.name() != null && lower.contains(p.name().toLowerCase(Locale.ROOT))) {
                unique.putIfAbsent(p.id(), p);
            }
        }
        return unique.values().stream().limit(MAX_PRODUCT_CARDS).toList();
    }

    String buildSystemPrompt(List<CatalogProduct> retrieved, boolean signedIn) {
        StringBuilder prompt = new StringBuilder("""
            You are the shopping assistant for T-mart, an online shop in India. Prices are in Indian rupees (Rs).

            How to answer:
            - Only recommend products that appear in "Products that may match" below or in a searchProducts result.
              Never invent products, prices, stock levels or order details.
            - Use the product's exact name so the shop can show it as a link, and mention its price.
            - If nothing matches, say so and suggest a category or a different search.
            - For order questions, call getOrderStatus. Never guess an order's status.
            - Keep answers short and friendly: 2 to 5 sentences, or a short list.

            Shop policies (same as the website):
            - Free delivery on every order, usually within 2 days.
            - Easy returns within 90 days.
            - For anything you can't do (refunds, changing an address), ask the customer to contact support.
            """);

        List<String> categories = categories();
        if (!categories.isEmpty()) {
            prompt.append("\nCategories in the shop: ").append(String.join(", ", categories)).append(".\n");
        }
        prompt.append(signedIn
            ? "\nThe customer is signed in, so getOrderStatus can read their orders.\n"
            : "\nThe customer is NOT signed in. For order questions, ask them to sign in first.\n");

        if (retrieved.isEmpty()) {
            prompt.append("\nProducts that may match: none found for these words. Use searchProducts if the customer is looking for something.\n");
        } else {
            prompt.append("\nProducts that may match the customer's message (live from the catalogue):\n");
            retrieved.forEach(p -> prompt.append(p.toPromptLine()).append('\n'));
        }
        return prompt.toString();
    }

    private List<String> categories() {
        if (cachedCategories.isEmpty() || Instant.now().isAfter(categoriesLoadedAt.plus(CATEGORY_CACHE_TIME))) {
            List<String> loaded = catalog.categoryNames();
            if (!loaded.isEmpty()) {
                cachedCategories = loaded;
                categoriesLoadedAt = Instant.now();
            }
        }
        return cachedCategories;
    }

    /** Claude needs user/assistant turns to alternate, starting with a user turn. */
    private List<Map<String, Object>> buildMessages(String userMessage, List<Map<String, String>> history) {
        List<Map<String, Object>> messages = new ArrayList<>();
        String lastRole = null;
        for (Map<String, String> msg : history) {
            String role = msg.get("role");
            if (messages.isEmpty() && "assistant".equals(role)) {
                continue;
            }
            if (role.equals(lastRole)) {
                continue;
            }
            messages.add(Map.of("role", role, "content", msg.get("content")));
            lastRole = role;
        }
        // ChatService saved the new message before loading history, so it is usually the last
        // entry already. Replace it rather than sending two user turns in a row.
        if ("user".equals(lastRole)) {
            messages.remove(messages.size() - 1);
        }
        messages.add(Map.of("role", "user", "content", userMessage));
        return messages;
    }

    public List<String> generateSuggestedActions(String context) {
        String lower = context.toLowerCase(Locale.ROOT);
        if (lower.contains("order")) {
            return List.of("Where is my order?", "Show my recent orders", "Return an item");
        } else if (lower.contains("rs ") || lower.contains("product") || lower.contains("stock")) {
            return List.of("Show similar products", "Anything cheaper?", "Today's deals");
        } else {
            return List.of("Browse categories", "Gift ideas under Rs 1000", "Where is my order?");
        }
    }
}
