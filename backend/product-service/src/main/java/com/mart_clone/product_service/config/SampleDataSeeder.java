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
 * Adds 50 sample products (8 categories, matching the home page tiles), each with an image
 * and a stock count, so the shop is not blank (issue 8).
 *
 * It adds only the products whose SKU is not in the database yet, so it is safe to run on
 * every start: an existing database with the old 12 samples just gets the 38 new ones, and
 * products you created yourself are never touched.
 *
 * Images are placeholder SVGs served by the frontend from /images/products/. Replace them
 * with real photos (for example in S3 + CloudFront) with POST /api/products/{id}/images.
 *
 * Turn off with SEED_SAMPLE_DATA=false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SampleDataSeeder implements ApplicationRunner {

    static final int DEFAULT_STOCK = 50;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    private record Sample(String sku, String name, String brand, String category, String price,
                          String originalPrice, String rating, int stock, String image, String description) {
    }

    private static final List<Sample> SAMPLES = List.of(
        new Sample("EL-001", "Wireless Headphones", "SoundMax", "Electronics", "2499.00", "3999.00", "4.50", 35, "headphones", "Over-ear Bluetooth headphones with 30-hour battery life."),
        new Sample("EL-002", "Smart Watch", "FitPulse", "Electronics", "3999.00", "5999.00", "4.30", 4, "smartwatch", "Fitness tracking, heart-rate monitor and notifications."),
        new Sample("EL-003", "Bluetooth Speaker", "SoundMax", "Electronics", "1499.00", "2499.00", "4.20", 50, "speaker", "Portable waterproof speaker with deep bass."),
        new Sample("EL-004", "Laptop Backpack", "UrbanGo", "Electronics", "1299.00", null, "4.40", 60, "backpack", "Padded 15.6 inch laptop backpack with USB charging port."),
        new Sample("EL-005", "Wireless Earbuds", "SoundMax", "Electronics", "1799.00", "2999.00", "4.10", 80, "earbuds", "True wireless earbuds with charging case and 24-hour total playback."),
        new Sample("EL-006", "Power Bank 20000mAh", "ChargeUp", "Electronics", "1399.00", "1999.00", "4.40", 70, "powerbank", "Fast-charging power bank with two USB ports and USB-C input."),
        new Sample("EL-007", "Wireless Mouse", "ClickPro", "Electronics", "599.00", "899.00", "4.30", 120, "mouse", "Silent-click wireless mouse with 12-month battery life."),
        new Sample("EL-008", "Mechanical Keyboard", "ClickPro", "Electronics", "3299.00", "4499.00", "4.60", 0, "keyboard", "Backlit mechanical keyboard with blue switches."),
        new Sample("EL-009", "USB-C Fast Charger", "ChargeUp", "Electronics", "899.00", "1299.00", "4.20", 90, "charger", "33 W USB-C wall charger for phones and tablets."),
        new Sample("HM-001", "Ceramic Coffee Mug Set", "HomeNest", "Home", "599.00", "899.00", "4.60", 45, "mug", "Set of 4 stoneware mugs, microwave safe."),
        new Sample("HM-002", "LED Desk Lamp", "BrightLite", "Home", "899.00", "1299.00", "4.10", 30, "lamp", "Dimmable desk lamp with three colour temperatures."),
        new Sample("HM-003", "Cotton Bedsheet", "HomeNest", "Home", "1099.00", null, "4.00", 40, "bedsheet", "King size 100% cotton bedsheet with two pillow covers."),
        new Sample("HM-004", "Scented Candle Set", "AromaGlow", "Home", "699.00", "999.00", "4.50", 55, "candle", "Three soy wax candles: lavender, vanilla and sandalwood."),
        new Sample("HM-005", "Cushion Covers (Set of 5)", "HomeNest", "Home", "549.00", "799.00", "4.20", 65, "cushion", "16 x 16 inch printed cotton cushion covers."),
        new Sample("HM-006", "Wall Clock", "BrightLite", "Home", "799.00", null, "4.00", 25, "clock", "Silent 12 inch wall clock with a wooden frame."),
        new Sample("HM-007", "Non-stick Frying Pan", "ChefMate", "Home", "999.00", "1499.00", "4.30", 35, "pan", "24 cm induction-friendly non-stick frying pan with glass lid."),
        new Sample("SP-001", "Yoga Mat", "FlexFit", "Sports", "799.00", "1199.00", "4.50", 70, "yogamat", "6 mm anti-slip yoga mat with carry strap."),
        new Sample("SP-002", "Running Shoes", "StrideOn", "Sports", "2999.00", "4499.00", "4.30", 28, "shoes", "Lightweight running shoes with cushioned sole."),
        new Sample("SP-003", "Steel Water Bottle", "FlexFit", "Sports", "499.00", null, "4.70", 150, "bottle", "1 litre insulated bottle, keeps drinks cold for 24 hours."),
        new Sample("SP-004", "Adjustable Dumbbells", "IronCore", "Sports", "2499.00", "3499.00", "4.40", 15, "dumbbell", "Pair of adjustable dumbbells, 2 to 10 kg each."),
        new Sample("SP-005", "Badminton Racket Set", "SmashPro", "Sports", "1199.00", "1699.00", "4.20", 40, "racket", "Two aluminium rackets, three shuttlecocks and a cover."),
        new Sample("SP-006", "Skipping Rope", "FlexFit", "Sports", "299.00", "449.00", "4.10", 110, "rope", "Adjustable skipping rope with ball-bearing handles."),
        new Sample("CL-001", "Cotton T-Shirt", "UrbanGo", "Clothing", "499.00", "799.00", "4.20", 200, "tshirt", "Regular fit round-neck cotton t-shirt."),
        new Sample("CL-002", "Denim Jacket", "UrbanGo", "Clothing", "2199.00", "2999.00", "4.40", 22, "jacket", "Classic blue denim jacket."),
        new Sample("CL-003", "Hooded Sweatshirt", "UrbanGo", "Clothing", "1299.00", "1799.00", "4.30", 48, "hoodie", "Fleece-lined pullover hoodie with front pocket."),
        new Sample("CL-004", "Cotton Kurta", "Desi Threads", "Clothing", "899.00", "1299.00", "4.50", 60, "kurta", "Straight-cut printed cotton kurta for everyday wear."),
        new Sample("CL-005", "Slim Fit Jeans", "UrbanGo", "Clothing", "1599.00", "2299.00", "4.10", 55, "jeans", "Stretch denim slim fit jeans."),
        new Sample("CL-006", "Cotton Socks (Pack of 6)", "StrideOn", "Clothing", "399.00", "599.00", "4.40", 140, "socks", "Breathable ankle socks in six colours."),
        new Sample("CL-007", "Wool Scarf", "Desi Threads", "Clothing", "699.00", null, "4.20", 33, "scarf", "Soft woollen scarf, 180 cm long."),
        new Sample("TY-001", "Building Blocks Set", "PlayNest", "Toys", "1499.00", "1999.00", "4.70", 38, "blocks", "500-piece building blocks set for ages 6 and up."),
        new Sample("TY-002", "Remote Control Car", "Zoomers", "Toys", "1799.00", "2499.00", "4.20", 3, "rccar", "Rechargeable off-road RC car with 2.4 GHz remote."),
        new Sample("TY-003", "Soft Teddy Bear", "PlayNest", "Toys", "699.00", "999.00", "4.80", 75, "teddy", "Huggable 40 cm plush teddy bear."),
        new Sample("TY-004", "Jigsaw Puzzle 1000 Pieces", "BrainBox", "Toys", "599.00", null, "4.50", 44, "puzzle", "1000-piece landscape jigsaw puzzle."),
        new Sample("TY-005", "Family Board Game", "BrainBox", "Toys", "899.00", "1199.00", "4.60", 36, "boardgame", "A strategy board game for 2 to 6 players, ages 8 and up."),
        new Sample("BT-001", "Aloe Vera Face Wash", "PureLeaf", "Beauty", "249.00", "349.00", "4.30", 160, "facewash", "Gentle daily face wash with aloe vera and neem."),
        new Sample("BT-002", "Sunscreen SPF 50", "PureLeaf", "Beauty", "449.00", "599.00", "4.40", 95, "sunscreen", "Lightweight, non-greasy sunscreen with SPF 50 PA+++."),
        new Sample("BT-003", "Herbal Shampoo", "PureLeaf", "Beauty", "349.00", null, "4.10", 120, "shampoo", "Sulphate-free shampoo with amla and hibiscus."),
        new Sample("BT-004", "Lip Balm (Pack of 3)", "Glowly", "Beauty", "299.00", "399.00", "4.50", 130, "lipbalm", "Tinted lip balms with shea butter."),
        new Sample("BT-005", "Moisturising Body Lotion", "Glowly", "Beauty", "399.00", "549.00", "4.30", 85, "lotion", "400 ml body lotion with cocoa butter."),
        new Sample("BT-006", "Hair Dryer", "Glowly", "Beauty", "1299.00", "1899.00", "4.20", 27, "hairdryer", "1200 W foldable hair dryer with two heat settings."),
        new Sample("GD-001", "Ceramic Plant Pots (Set of 3)", "GreenThumb", "Garden", "799.00", "1099.00", "4.40", 42, "plantpot", "Glazed ceramic pots with drainage holes and saucers."),
        new Sample("GD-002", "Garden Tool Kit", "GreenThumb", "Garden", "999.00", "1399.00", "4.30", 30, "gardentools", "Trowel, fork, pruner and gloves in a carry bag."),
        new Sample("GD-003", "Watering Can", "GreenThumb", "Garden", "449.00", null, "4.10", 58, "wateringcan", "5 litre watering can with a removable sprinkler head."),
        new Sample("GD-004", "Organic Potting Soil", "EarthMix", "Garden", "349.00", "449.00", "4.50", 100, "soil", "5 kg ready-to-use potting mix with compost."),
        new Sample("GD-005", "Solar Garden Lights", "BrightLite", "Garden", "1199.00", "1699.00", "4.20", 34, "solarlight", "Pack of 6 solar stake lights that switch on at dusk."),
        new Sample("BK-001", "Cooking Made Simple", "T-mart Books", "Books", "399.00", "499.00", "4.60", 65, "cookbook", "100 easy home recipes with step-by-step photos."),
        new Sample("BK-002", "Learn to Code with Java", "T-mart Books", "Books", "599.00", "799.00", "4.70", 50, "javabook", "A beginner's guide to programming, from variables to web apps."),
        new Sample("BK-003", "Stories for Bedtime", "T-mart Books", "Books", "299.00", null, "4.80", 80, "storybook", "Twenty illustrated short stories for children."),
        new Sample("BK-004", "Daily Planner 2027", "PaperLeaf", "Books", "349.00", "449.00", "4.40", 90, "planner", "Undated hardcover planner with weekly and monthly pages."),
        new Sample("BK-005", "Mindful Mornings", "T-mart Books", "Books", "349.00", null, "4.30", 40, "selfhelp", "Short daily habits for calmer, more focused mornings.")
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Map<String, Category> categories = new HashMap<>();
        int added = 0;
        for (Sample s : SAMPLES) {
            if (productRepository.findBySku(s.sku()).isPresent()) {
                continue;
            }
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
                .stockQuantity(s.stock())
                .category(category)
                .build();
            product.addImage("/images/products/" + s.image() + ".svg", true);
            productRepository.save(product);
            added++;
        }

        // Products created before stock existed have no stock number: give them some.
        int backfilled = productRepository.fillMissingStock(DEFAULT_STOCK);

        if (added > 0 || backfilled > 0) {
            log.info("Seeded {} sample products, set stock on {} older products", added, backfilled);
        }
    }
}
