package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class BedrockService {

    private final BedrockRuntimeClient bedrockClient;
    private final ObjectMapper objectMapper;

    @Value("${bedrock.model.id:anthropic.claude-3-sonnet-20240229-v1:0}")
    private String modelId;

    @Value("${bedrock.max.tokens:2000}")
    private int maxTokens;

    @Value("${bedrock.temperature:0.7}")
    private double temperature;

    public String generateResponse(String userMessage, List<Map<String, String>> conversationHistory) {
        try {
            // Build messages for Claude
            String systemPrompt = buildSystemPrompt();
            
            // Prepare request payload for Claude 3
            Map<String, Object> requestBody = Map.of(
                "anthropic_version", "bedrock-2023-05-31",
                "max_tokens", maxTokens,
                "temperature", temperature,
                "system", systemPrompt,
                "messages", buildMessages(userMessage, conversationHistory)
            );

            String requestBodyJson = objectMapper.writeValueAsString(requestBody);
            log.debug("Bedrock request: {}", requestBodyJson);

            // Invoke Bedrock
            InvokeModelRequest request = InvokeModelRequest.builder()
                    .modelId(modelId)
                    .body(SdkBytes.fromUtf8String(requestBodyJson))
                    .build();

            InvokeModelResponse response = bedrockClient.invokeModel(request);
            String responseBody = response.body().asUtf8String();
            log.debug("Bedrock response: {}", responseBody);

            // Parse response
            JsonNode jsonResponse = objectMapper.readTree(responseBody);
            JsonNode content = jsonResponse.get("content");
            
            if (content != null && content.isArray() && content.size() > 0) {
                return content.get(0).get("text").asText();
            }

            return "I apologize, but I couldn't generate a response. Please try again.";

        } catch (Exception e) {
            log.error("Error calling Bedrock API", e);
            return "I'm experiencing technical difficulties. Please try again in a moment.";
        }
    }

    private String buildSystemPrompt() {
        return """
            You are a helpful e-commerce assistant for Thanga-mart, an online shopping platform.
            
            Your role is to:
            - Help customers find products they're looking for
            - Answer questions about orders, shipping, and returns
            - Provide product recommendations based on customer preferences
            - Assist with account-related queries
            - Be friendly, professional, and concise
            
            Available information you can help with:
            - Product catalog (electronics, home goods, sports, toys, beauty, garden, books)
            - Order tracking and status
            - Shipping policies (free 2-day shipping on orders over $35)
            - Return policy (90-day returns)
            - mart+ membership benefits
            
            Always maintain a helpful and customer-focused tone. If you don't know something,
            politely direct the customer to contact support.
            """;
    }

    private List<Map<String, String>> buildMessages(String userMessage, 
                                                     List<Map<String, String>> history) {
        List<Map<String, String>> messages = new java.util.ArrayList<>();
        
        String lastRole = null;
        
        // Process history and ensure alternation
        for (Map<String, String> msg : history) {
            String role = msg.get("role");
            
            // Skip if first message is assistant (Claude requires user first)
            if (messages.isEmpty() && "assistant".equals(role)) {
                continue;
            }
            
            // Skip consecutive messages with same role
            if (lastRole != null && lastRole.equals(role)) {
                log.warn("Skipping consecutive {} message to maintain alternation", role);
                continue;
            }
            
            messages.add(msg);
            lastRole = role;
        }
        
        // Add current user message
        // If last message in history was also "user", don't add duplicate
        if (!"user".equals(lastRole)) {
            messages.add(Map.of(
                "role", "user",
                "content", userMessage
            ));
        } else {
            // Replace the last user message with the new one
            log.warn("Replacing last user message to avoid consecutive user messages");
            if (!messages.isEmpty()) {
                messages.remove(messages.size() - 1);
            }
            messages.add(Map.of(
                "role", "user",
                "content", userMessage
            ));
        }
        
        return messages;
    }

    public List<String> generateSuggestedActions(String context) {
        // Generate contextual action suggestions
        if (context.toLowerCase().contains("order")) {
            return List.of("Track my order", "View order history", "Return an item");
        } else if (context.toLowerCase().contains("product")) {
            return List.of("Search products", "View deals", "Add to cart");
        } else {
            return List.of("Browse categories", "View my cart", "Contact support");
        }
    }
}