package com.mart_clone.chat_service.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.common.client.ServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the REAL catalogue from product-service over HTTP, so the chatbot talks about
 * products that exist instead of making them up.
 *
 * If product-service is down, every method returns an empty list: the chat still works,
 * it just knows less.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductCatalogClient {

    private static final Pattern NON_WORD = Pattern.compile("[^a-z0-9]+");

    /** Words that never help find a product ("show me something under 2000"). */
    private static final Set<String> STOP_WORDS = Set.of(
        "a", "an", "the", "and", "or", "for", "with", "without", "from", "about", "under", "below", "above",
        "over", "less", "more", "than", "cheap", "cheaper", "cheapest", "best", "good", "nice", "new",
        "i", "me", "my", "you", "your", "we", "our", "it", "is", "are", "am", "be", "was", "do", "does", "did",
        "can", "could", "would", "should", "will", "want", "need", "looking", "look", "find", "show", "tell",
        "have", "has", "any", "some", "something", "anything", "please", "thanks", "thank", "hi", "hello",
        "hey", "what", "which", "who", "how", "where", "when", "why", "that", "this", "these", "those",
        "there", "here", "to", "of", "in", "on", "at", "by", "as", "if", "so", "not", "no", "yes",
        "buy", "get", "price", "prices", "cost", "rs", "rupees", "inr", "product", "products", "item",
        "items", "recommend", "recommendation", "suggest", "gift", "like", "love", "much", "many",
        "order", "orders", "status", "track", "tracking", "where's", "delivery", "shipping");

    private final ServiceClient serviceClient;
    private final ObjectMapper objectMapper;

    /**
     * RAG step ("retrieval"): find products that match the words in a customer's message,
     * so they can be put in the system prompt before Claude answers.
     */
    public List<CatalogProduct> findRelevant(String message, int limit) {
        List<String> keywords = keywords(message);
        if (keywords.isEmpty()) {
            return List.of();
        }
        // Search each keyword and count how many keywords each product matched.
        Map<Long, CatalogProduct> byId = new LinkedHashMap<>();
        Map<Long, Integer> hits = new LinkedHashMap<>();
        for (String keyword : keywords) {
            for (CatalogProduct p : search(keyword, 10)) {
                byId.putIfAbsent(p.id(), p);
                hits.merge(p.id(), 1, Integer::sum);
            }
        }
        return byId.values().stream()
            .sorted((a, b) -> hits.get(b.id()) - hits.get(a.id()))
            .limit(limit)
            .toList();
    }

    /** Used by the searchProducts tool. Every filter is optional. */
    public List<CatalogProduct> search(String query, String category, BigDecimal maxPrice, int limit) {
        List<CatalogProduct> found = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            found.addAll(search(query.trim(), 30));
            // "wireless headphones" as one phrase may match nothing; try the single words too.
            if (found.isEmpty()) {
                keywords(query).forEach(k -> search(k, 30).stream()
                    .filter(p -> found.stream().noneMatch(f -> f.id().equals(p.id())))
                    .forEach(found::add));
            }
        } else if (category != null && !category.isBlank()) {
            found.addAll(byCategory(category));
        }
        return found.stream()
            .filter(p -> category == null || category.isBlank() || category.equalsIgnoreCase(p.category()))
            .filter(p -> maxPrice == null || p.price().compareTo(maxPrice) <= 0)
            .limit(limit)
            .toList();
    }

    public List<String> categoryNames() {
        try {
            JsonNode categories = serviceClient.get("product", "/categories", JsonNode.class);
            List<String> names = new ArrayList<>();
            if (categories != null) {
                categories.forEach(c -> names.add(c.path("name").asText()));
            }
            return names;
        } catch (Exception e) {
            log.warn("Could not load categories: {}", e.getMessage());
            return List.of();
        }
    }

    private List<CatalogProduct> search(String query, int size) {
        String q = UriUtils.encodeQueryParam(query, StandardCharsets.UTF_8);
        return readPage("/search?q=" + q + "&size=" + size);
    }

    private List<CatalogProduct> byCategory(String category) {
        try {
            JsonNode categories = serviceClient.get("product", "/categories", JsonNode.class);
            if (categories != null) {
                for (JsonNode c : categories) {
                    if (category.equalsIgnoreCase(c.path("name").asText())) {
                        return readPage("/category/" + c.path("id").asLong() + "?size=30");
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not load category {}: {}", category, e.getMessage());
        }
        return List.of();
    }

    /** product-service returns a Spring Page: {"content": [ ...products... ], ...}. */
    private List<CatalogProduct> readPage(String path) {
        try {
            JsonNode page = serviceClient.get("product", path, JsonNode.class);
            List<CatalogProduct> products = new ArrayList<>();
            if (page != null && page.has("content")) {
                for (JsonNode node : page.get("content")) {
                    products.add(objectMapper.treeToValue(node, CatalogProduct.class));
                }
            }
            return products;
        } catch (Exception e) {
            log.warn("Product search {} failed: {}", path, e.getMessage());
            return List.of();
        }
    }

    /**
     * "Do you have wireless headphones under 3000?" -> [wireless, headphone].
     * Drops filler words and numbers, and a plural "s" so "mugs" also finds "Mug".
     * At most 4 words, so one message never makes more than 4 calls to product-service.
     */
    static List<String> keywords(String message) {
        if (message == null) {
            return List.of();
        }
        List<String> words = new ArrayList<>();
        for (String word : NON_WORD.split(message.toLowerCase(Locale.ROOT))) {
            if (word.length() < 3 || STOP_WORDS.contains(word) || word.chars().allMatch(Character::isDigit)) {
                continue;
            }
            if (word.length() > 4 && word.endsWith("s") && !word.endsWith("ss")) {
                word = word.substring(0, word.length() - 1);
            }
            if (!words.contains(word)) {
                words.add(word);
            }
            if (words.size() == 4) {
                break;
            }
        }
        return words;
    }
}
