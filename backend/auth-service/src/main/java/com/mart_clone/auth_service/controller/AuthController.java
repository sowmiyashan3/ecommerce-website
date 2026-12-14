package com.mart_clone.auth_service.controller;

import com.mart_clone.auth_service.config.AuthProperties;
import com.mart_clone.auth_service.dto.AuthResponse;
import com.mart_clone.auth_service.dto.LoginRequest;
import com.mart_clone.auth_service.dto.RegisterRequest;
import com.mart_clone.auth_service.dto.UserDTO;
import com.mart_clone.auth_service.service.AuthService;
import com.mart_clone.auth_service.service.RefreshTokenService;
import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.MessageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

// Login, register, refresh and logout endpoints
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties properties;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthService.LoginResult result = authService.register(request);
        return withCookie(ResponseEntity.status(HttpStatus.CREATED), result);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withCookie(ResponseEntity.ok(), authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = "${app.auth.cookie.name:refresh_token}", required = false) String refreshToken) {
        return withCookie(ResponseEntity.ok(), authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(@CookieValue(name = "${app.auth.cookie.name:refresh_token}", required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
            .body(new MessageResponse("Logged out"));
    }

    @GetMapping("/me")
    public UserDTO me() {
        return authService.getUser(CurrentUser.id());
    }

    // Used by user-service, users can only read themselves
    @GetMapping("/user/{userId}")
    public UserDTO getUser(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return authService.getUser(userId);
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("Auth service is running");
    }

    private ResponseEntity<AuthResponse> withCookie(ResponseEntity.BodyBuilder builder, AuthService.LoginResult result) {
        return builder
            .header(HttpHeaders.SET_COOKIE, cookie(result.refreshToken(), refreshTokenService.ttl()).toString())
            .body(result.response());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        AuthProperties.Cookie c = properties.getCookie();
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(c.getName(), value)
            .httpOnly(true)
            .secure(c.isSecure())
            .sameSite(c.getSameSite())
            .path(c.getPath())
            .maxAge(maxAge);
        if (StringUtils.hasText(c.getDomain())) {
            builder.domain(c.getDomain());
        }
        return builder.build();
    }
}
