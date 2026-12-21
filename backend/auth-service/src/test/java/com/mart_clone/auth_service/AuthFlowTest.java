package com.mart_clone.auth_service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The login flow that was broken (issue 1), end to end. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Test
    void registerLoginMeRefreshLogout() throws Exception {
        String body = """
            {"email":"Asha@Example.com","password":"password123","firstName":"Asha","lastName":"K"}
            """;
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.email").value("asha@example.com"))
            .andExpect(jsonPath("$.user.roles[0]").value("ROLE_USER"));

        MvcResult login = mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"asha@example.com\",\"password\":\"password123\"}"))
            .andExpect(status().isOk())
            .andReturn();
        String accessToken = json(login).get("accessToken").asText();
        Cookie refresh = login.getResponse().getCookie("refresh_token");
        assertThat(refresh).isNotNull();
        assertThat(refresh.isHttpOnly()).isTrue();

        // Protected endpoint works with the token (it returned 403 before).
        mvc.perform(get("/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("asha@example.com"));

        // ...and is rejected without it.
        mvc.perform(get("/me")).andExpect(status().isUnauthorized());

        // Refresh gives a new access token and rotates the cookie.
        MvcResult refreshed = mvc.perform(post("/refresh").cookie(refresh))
            .andExpect(status().isOk())
            .andReturn();
        Cookie rotated = refreshed.getResponse().getCookie("refresh_token");
        assertThat(rotated.getValue()).isNotEqualTo(refresh.getValue());

        // The old refresh token cannot be used again.
        mvc.perform(post("/refresh").cookie(refresh)).andExpect(status().isUnauthorized());

        // Logout ends the session.
        mvc.perform(post("/logout").cookie(rotated)).andExpect(status().isOk());
        mvc.perform(post("/refresh").cookie(rotated)).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"b@example.com\",\"password\":\"password123\",\"firstName\":\"B\",\"lastName\":\"B\"}"));
        mvc.perform(post("/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"b@example.com\",\"password\":\"wrong-pass\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void usersCannotReadOtherUsers() throws Exception {
        MvcResult r = mvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"c@example.com\",\"password\":\"password123\",\"firstName\":\"C\",\"lastName\":\"C\"}"))
            .andReturn();
        JsonNode json = json(r);
        long myId = json.get("user").get("id").asLong();
        String token = json.get("accessToken").asText();

        mvc.perform(get("/user/" + myId).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/user/" + (myId + 1000)).header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString());
    }
}
