package com.mart_clone.chat_service.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * The product fields the chatbot needs, read from product-service's ProductDTO.
 * Unknown fields are ignored, so product-service can add fields without breaking chat.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogProduct(Long id, String name, String description, String brand, BigDecimal price,
                             BigDecimal originalPrice, String category, BigDecimal rating,
                             Integer stockQuantity, String primaryImage, Boolean isActive) {

    public boolean inStock() {
        return stockQuantity == null || stockQuantity > 0;
    }

    /** One short line per product for the system prompt. */
    public String toPromptLine() {
        StringBuilder line = new StringBuilder()
            .append("- [id ").append(id).append("] ").append(name);
        if (brand != null) {
            line.append(" by ").append(brand);
        }
        line.append(" | ").append(category).append(" | Rs ").append(price.toPlainString());
        if (originalPrice != null && originalPrice.compareTo(price) > 0) {
            line.append(" (was Rs ").append(originalPrice.toPlainString()).append(")");
        }
        if (rating != null) {
            line.append(" | rating ").append(rating.toPlainString());
        }
        line.append(" | ").append(stockLabel());
        line.append(" | page /product/").append(id);
        return line.toString();
    }

    public String stockLabel() {
        if (stockQuantity == null) {
            return "in stock";
        }
        if (stockQuantity <= 0) {
            return "OUT OF STOCK";
        }
        return stockQuantity <= 5 ? "only " + stockQuantity + " left" : "in stock";
    }
}
