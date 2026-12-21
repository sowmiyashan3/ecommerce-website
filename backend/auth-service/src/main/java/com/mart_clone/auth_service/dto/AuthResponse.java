package com.mart_clone.auth_service.dto;

import java.time.Instant;

// Login response, refresh token goes in a cookie not here
public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserDTO user) {

    public static AuthResponse bearer(String accessToken, Instant expiresAt, UserDTO user) {
        return new AuthResponse(accessToken, "Bearer", expiresAt, user);
    }
}
