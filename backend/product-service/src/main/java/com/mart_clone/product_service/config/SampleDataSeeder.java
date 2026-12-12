package com.mart_clone.product_service.config;

import com.mart_clone.product_service.model.Category;
import com.mart_clone.product_service.model.Product;
import com.mart_clone.product_service.repository.CategoryRepository;
import com.mart_clone.product_service.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fills an EMPTY catalogue with sample categories and products, each with an image,
 * so the shop is not blank on first run (issue 8). Images are placeholder SVGs served
 * by the frontend from /images/products/. Replace them with real photos (for example
 * in S3 + CloudFront) and update the URLs with POST /api/products/{id}/images.
 *
 * Turn off with SEED_SAMPLE_DATA=false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SampleDataSeeder implements ApplicationRunner {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    private record Sample(String sku, String name, String brand, String category, String price,
                          String originalPrice, String rating, String image, String description) {
    }

    private static final List<Sample> SAMPLES = List.of(
        new Sample("EL-001", "Wireless Headphones", "SoundMax", "Electronics", "2499.00", "3999.00", "4.50", "headphones", "Over-ear Bluetooth headphones with 30-hour battery life."),
        new Sample("EL-002", "Smart Watch", "FitPulse", "Electronics", "3999.00", "5999.00", "4.30", "smartwatch", "Fitness tracking, heart-rate monitor and notifications."),
        new Sample("EL-003", "Bluetooth Speaker", "SoundMax", "Electronics", "1499.00", "2499.00", "4.20", "speaker", "Portable waterproof speaker with deep bass."),
        new Sample("EL-004", "Laptop Backpack", "UrbanGo", "Electronics", "1299.00", null, "4.40", "backpack", "Padded 15.6 inch laptop backpack with USB charging port."),
        new Sample("HM-001", "Ceramic Coffee Mug Set", "HomeNest", "Home", "599.00", "899.00", "4.60", "mug", "Set of 4 stoneware mugs, microwave safe."),
        new Sample("HM-002", "LED Desk Lamp", "BrightLite", "Home", "899.00", "1299.00", "4.10", "lamp", "Dimmable desk lamp with three colour temperatures."),
        new Sample("HM-003", "Cotton Bedsheet", "HomeNest", "Home", "1099.00", null, "4.00", "bedsheet", "King size 100% cotton bedsheet with two pillow covers."),
        new Sample("SP-001", "Yoga Mat", "FlexFit", "Sports", "799.00", "1199.00", "4.50", "yogamat", "6 mm anti-slip yoga mat with carry strap."),
        new Sample("SP-002", "Running Shoes", "StrideOn", "Sports", "2999.00", "4499.00", "4.30", "shoes", "Lightweight running shoes with cushioned sole."),
        new Sample("SP-003", "Steel Water Bottle", "FlexFit", "Sports", "499.00", null, "4.70", "bottle", "1 litre insulated bottle, keeps drinks cold for 24 hours."),
        new Sample("CL-001", "Cotton T-Shirt", "UrbanGo", "Clothing", "499.00", "799.00", "4.20", "tshirt", "Regular fit round-neck cotton t-shirt."),
        new Sample("CL-002", "Denim Jacket", "UrbanGo", "Clothing", "2199.00", "2999.00", "4.40", "jacket", "Classic blue denim jacket.")
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (productRepository.count() > 0) {
            return;
        }
        Map<String, Category> categories = new HashMap<>();
        for (Sample s : SAMPLES) {
            Category category = categories.computeIfAbsent(s.category(), name ->
                categoryRepository.findByNameIgnoreCase(name)
                    .orElseGet(() -> categoryRepository.save(Category.builder().name(name).build())));

            Product product = Product.builder()
                .sku(s.sku())
                .name(s.name())
                .brand(s.brand())
                .description(s.description())
                .price(new BigDecimal(s.price()))
                .originalPrice(s.originalPrice() == null ? null : new BigDecimal(s.originalPrice()))
                .rating(new BigDecimal(s.rating()))
                .reviewCount(0)
                .category(category)
                .build();
            product.addImage("/images/products/" + s.image() + ".svg", true);
            productRepository.save(product);
        }
        log.info("Seeded {} sample products", SAMPLES.size());
    }
}
