package com.mart_clone.product_service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.product_service.config.SampleDataSeeder;
import com.mart_clone.product_service.model.Product;
import com.mart_clone.product_service.repository.ProductRepository;
import com.mart_clone.product_service.stock.OrderPlacedEvent;
import com.mart_clone.product_service.stock.StockUpdateListener;
import com.mart_clone.product_service.stock.StockUpdateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class StockAndSeedTest {

    @Autowired
    private ProductRepository products;
    @Autowired
    private SampleDataSeeder seeder;
    @Autowired
    private StockUpdateService stockUpdates;

    @Test
    void seedsFiftyProductsOnceAndEveryOneHasStock() {
        assertThat(products.count()).isEqualTo(50);
        seeder.run(new DefaultApplicationArguments());   // second start: nothing new
        assertThat(products.count()).isEqualTo(50);
        assertThat(products.findAll()).allSatisfy(p -> assertThat(p.getStockQuantity()).isNotNull());
    }

    @Test
    void orderLowersStockOnceEvenIfTheMessageArrivesTwice() {
        Product mug = products.findBySku("HM-001").orElseThrow();
        int before = mug.getStockQuantity();
        OrderPlacedEvent event = new OrderPlacedEvent(9001L, List.of(new OrderPlacedEvent.Item(mug.getId(), 2)));

        assertThat(stockUpdates.applyOrder(event)).isTrue();
        assertThat(stockUpdates.applyOrder(event)).isFalse();   // duplicate delivery

        assertThat(products.findBySku("HM-001").orElseThrow().getStockQuantity()).isEqualTo(before - 2);
    }

    @Test
    void stockNeverGoesBelowZero() {
        Product car = products.findBySku("TY-002").orElseThrow();   // seeded with 3
        stockUpdates.applyOrder(new OrderPlacedEvent(9002L, List.of(new OrderPlacedEvent.Item(car.getId(), 10))));
        assertThat(products.findBySku("TY-002").orElseThrow().getStockQuantity()).isZero();
    }

    @Test
    void readsBothRawAndSnsWrappedMessages() throws Exception {
        StockUpdateListener listener = new StockUpdateListener(null, null, new ObjectMapper());
        Method unwrap = StockUpdateListener.class.getDeclaredMethod("unwrap", String.class);
        unwrap.setAccessible(true);

        String raw = "{\"orderId\":7,\"items\":[]}";
        String wrapped = "{\"Type\":\"Notification\",\"Message\":\"{\\\"orderId\\\":7,\\\"items\\\":[]}\"}";
        assertThat(unwrap.invoke(listener, raw).toString()).contains("\"orderId\":7");
        assertThat(unwrap.invoke(listener, wrapped).toString()).contains("\"orderId\":7");
    }
}
