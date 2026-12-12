package com.mart_clone.auth_service.dto;

import java.time.Instant;

/**
 * Returned by register, login and refresh. The refresh token is NOT in the body:
 * it is set as an HttpOnly cookie that JavaScript cannot read.
 */
public record AuthResponse(String accessToken, String tokenType, Instant expiresAt, UserDTO user) {

    public static AuthResponse bearer(String accessToken, Instant expiresAt, UserDTO user) {
        return new AuthResponse(accessToken, "Bearer", expiresAt, user);
    }
}
