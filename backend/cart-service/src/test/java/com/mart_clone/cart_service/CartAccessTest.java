package com.mart_clone.cart_service;

import com.mart_clone.common.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Users must not be able to open each other's carts (issue 11). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CartAccessTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtService jwtService;

    @Test
    void ownCartIsAllowedOtherCartIsForbidden() throws Exception {
        String token = jwtService.createAccessToken(1L, "one@example.com", List.of("ROLE_USER"));

        mvc.perform(get("/1").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/2").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
        mvc.perform(get("/1")).andExpect(status().isUnauthorized());
    }
}
