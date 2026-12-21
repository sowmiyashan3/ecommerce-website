package com.mart_clone.chat_service.catalog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductCatalogClientTest {

    @Test
    void keywordsDropFillerWordsNumbersAndPlurals() {
        assertThat(ProductCatalogClient.keywords("Do you have wireless headphones under 3000?"))
            .containsExactly("wireless", "headphone");
    }

    @Test
    void keywordsAreCappedAtFour() {
        assertThat(ProductCatalogClient.keywords("red cotton running shoes jacket bottle lamp")).hasSize(4);
    }

    @Test
    void greetingHasNoKeywords() {
        assertThat(ProductCatalogClient.keywords("hi, how are you?")).isEmpty();
    }
}
