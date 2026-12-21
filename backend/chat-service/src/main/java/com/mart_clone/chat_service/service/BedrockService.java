package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.chat_service.catalog.CatalogProduct;
import com.mart_clone.chat_service.catalog.ProductCatalogClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.Tool;
import software.amazon.awssdk.services.bedrockruntime.model.ToolConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.ToolInputSchema;
import software.amazon.awssdk.services.bedrockruntime.model.ToolResultBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ToolResultContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ToolResultStatus;
import software.amazon.awssdk.services.bedrockruntime.model.ToolSpecification;
import software.amazon.awssdk.services.bedrockruntime.model.ToolUseBlock;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Calls the Bedrock model with product search and tool use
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

    // Only sent if set
    @Value("${app.bedrock.temperature:}")
    private String temperature;

    // Optional effort setting (low, medium, high)
    @Value("${app.bedrock.effort:}")
    private String effort;

    private volatile List<String> cachedCategories = List.of();
    private volatile Instant categoriesLoadedAt = Instant.EPOCH;

    // Answer text plus the products it mentioned
    public record Reply(String text, List<CatalogProduct> products) {
    }

    public Reply generateResponse(String userMessage, List<Map<String, String>> conversationHistory, Long userId) {
        try {
            List<CatalogProduct> retrieved = catalog.findRelevant(userMessage, 6);
            List<CatalogProduct> seen = new ArrayList<>(retrieved);
            String systemPrompt = buildSystemPrompt(retrieved, userId != null);
            List<Message> messages = buildMessages(userMessage, conversationHistory);

            for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
                ConverseResponse response = converse(systemPrompt, messages);
                Message answer = response.output().message();
                StopReason stopReason = response.stopReason();

                if (stopReason == StopReason.GUARDRAIL_INTERVENED || stopReason == StopReason.CONTENT_FILTERED
                        || "refusal".equals(response.stopReasonAsString())) {
                    return new Reply("Sorry, I can't help with that. Is there something in the shop I can help you find?", List.of());
                }

                if (stopReason == StopReason.TOOL_USE) {
                    // Keep the model's message as is and answer all tool calls together
                    messages.add(answer);
                    List<ContentBlock> results = new ArrayList<>();
                    for (ContentBlock block : answer.content()) {
                        ToolUseBlock call = block.toolUse();
                        if (call == null) {
                            continue;
                        }
                        JsonNode input = Documents.toJson(call.input(), objectMapper);
                        log.info("Model called tool {} with {}", call.name(), input);
                        ChatTools.Result result = tools.run(call.name(), input, userId);
                        seen.addAll(result.products());
                        ToolResultBlock.Builder toolResult = ToolResultBlock.builder()
                            .toolUseId(call.toolUseId())
                            .content(ToolResultContentBlock.fromText(result.content()));
                        if (result.isError()) {
                            toolResult.status(ToolResultStatus.ERROR);
                        }
                        results.add(ContentBlock.fromToolResult(toolResult.build()));
                    }
                    messages.add(Message.builder().role(ConversationRole.USER).content(results).build());
                    continue;
                }

                String text = textOf(answer);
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

    // One Converse API call (works for any Bedrock model)
    private ConverseResponse converse(String systemPrompt, List<Message> messages) {
        InferenceConfiguration.Builder inference = InferenceConfiguration.builder().maxTokens(maxTokens);
        if (!temperature.isBlank()) {
            inference.temperature(Float.parseFloat(temperature));
        }
        ConverseRequest.Builder request = ConverseRequest.builder()
            .modelId(modelId)
            .system(SystemContentBlock.fromText(systemPrompt))
            .messages(messages)
            .toolConfig(toolConfig())
            .inferenceConfig(inference.build());
        // "effort" is a Claude-only setting, passed straight through to the model.
        if (!effort.isBlank() && modelId.contains("anthropic.")) {
            request.additionalModelRequestFields(Document.mapBuilder()
                .putDocument("output_config", Document.mapBuilder().putString("effort", effort).build())
                .build());
        }
        return bedrockClient.converse(request.build());
    }

    private ToolConfiguration toolConfig() {
        List<Tool> specs = new ArrayList<>();
        for (Map<String, Object> def : tools.definitions()) {
            specs.add(Tool.fromToolSpec(ToolSpecification.builder()
                .name((String) def.get("name"))
                .description((String) def.get("description"))
                .inputSchema(ToolInputSchema.fromJson(Documents.fromJson(objectMapper.valueToTree(def.get("input_schema")))))
                .build()));
        }
        return ToolConfiguration.builder().tools(specs).build();
    }

    // Join the text blocks of the answer
    private static String textOf(Message message) {
        StringBuilder text = new StringBuilder();
        for (ContentBlock block : message.content()) {
            if (block.text() != null) {
                text.append(block.text());
            }
        }
        return text.toString().trim();
    }

    // Products whose name shows up in the answer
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

    // Turns must alternate and start with the user
    private List<Message> buildMessages(String userMessage, List<Map<String, String>> history) {
        List<Message> messages = new ArrayList<>();
        String lastRole = null;
        for (Map<String, String> msg : history) {
            String role = msg.get("role");
            String content = msg.get("content");
            if (messages.isEmpty() && "assistant".equals(role)) {
                continue;
            }
            if (role.equals(lastRole) || content == null || content.isBlank()) {
                continue;
            }
            messages.add(text("assistant".equals(role) ? ConversationRole.ASSISTANT : ConversationRole.USER, content));
            lastRole = role;
        }
        // Replace the last user message instead of adding a second one
        if ("user".equals(lastRole)) {
            messages.remove(messages.size() - 1);
        }
        messages.add(text(ConversationRole.USER, userMessage));
        return messages;
    }

    private static Message text(ConversationRole role, String content) {
        return Message.builder().role(role).content(ContentBlock.fromText(content)).build();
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
