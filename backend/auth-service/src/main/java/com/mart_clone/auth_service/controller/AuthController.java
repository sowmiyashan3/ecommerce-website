package com.mart_clone.auth_service.controller;

import com.mart_clone.auth_service.dto.*;
import com.mart_clone.auth_service.service.JwtAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping
@RequiredArgsConstructor
@Slf4j
public class AuthController {
    
    private final JwtAuthService authService;
    
    @PostMapping("/register")
    public ResponseEntity<JwtAuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        
        log.info("Register request received for email: {}", request.getEmail());
        JwtAuthResponse response = authService.register(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @PostMapping("/login")
    public ResponseEntity<JwtAuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        
        log.info("Login request received for email: {}", request.getEmail());
        JwtAuthResponse response = authService.login(request, httpRequest);
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/refresh")
    public ResponseEntity<JwtAuthResponse> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request) {
        
        log.info("Token refresh request received");
        JwtAuthResponse response = authService.refreshToken(request.getRefreshToken());
        return ResponseEntity.ok(response);
    }
    
    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(HttpServletRequest request) {
        String token = extractToken(request);
        
        if (token != null) {
            authService.logout(token);
        }
        
        return ResponseEntity.ok(new MessageResponse("Logged out successfully"));
    }
    
    @GetMapping("/me")
    public ResponseEntity<UserDTO> getCurrentUser(HttpServletRequest request) {
        String token = extractToken(request);
        
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        
        UserDTO user = authService.getCurrentUser(token);
        return ResponseEntity.ok(user);
    }
    
    @GetMapping("/user/{userId}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable Long userId) {
        return ResponseEntity.ok(authService.getUserById(userId));
    }

    @GetMapping("/validate")
    public ResponseEntity<SessionValidationResponse> validateToken(
            HttpServletRequest request) {
        
        String token = extractToken(request);
        
        if (token == null) {
            return ResponseEntity.ok(
                SessionValidationResponse.builder()
                    .valid(false)
                    .message("No token found")
                    .build()
            );
        }
        
        try {
            UserDTO user = authService.getCurrentUser(token);
            return ResponseEntity.ok(
                SessionValidationResponse.builder()
                    .valid(true)
                    .user(user)
                    .message("Token is valid")
                    .build()
            );
        } catch (Exception e) {
            return ResponseEntity.ok(
                SessionValidationResponse.builder()
                    .valid(false)
                    .message("Invalid or expired token")
                    .build()
            );
        }
    }
    
    @GetMapping("/health")
    public ResponseEntity<MessageResponse> health() {
        return ResponseEntity.ok(new MessageResponse("Auth service is running"));
    }
    
    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        
        return null;
    }
}