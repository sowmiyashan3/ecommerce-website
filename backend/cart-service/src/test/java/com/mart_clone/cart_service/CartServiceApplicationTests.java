package com.mart_clone.cart_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Starts the whole service against an in-memory database. */
@SpringBootTest
@ActiveProfiles("test")
class CartServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}
