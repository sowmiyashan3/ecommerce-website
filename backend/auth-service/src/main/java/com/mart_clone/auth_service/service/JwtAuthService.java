package com.mart_clone.auth_service.service;

import com.mart_clone.auth_service.dto.JwtAuthResponse;
import com.mart_clone.auth_service.dto.LoginRequest;
import com.mart_clone.auth_service.dto.RegisterRequest;
import com.mart_clone.auth_service.dto.UserDTO;
import com.mart_clone.auth_service.exception.AuthenticationException;
import com.mart_clone.auth_service.model.Role;
import com.mart_clone.auth_service.model.User;
import com.mart_clone.auth_service.repository.RoleRepository;
import com.mart_clone.auth_service.repository.UserRepository;
import com.mart_clone.auth_service.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class JwtAuthService {
    
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final RedisTemplate<String, Object> redisTemplate;
    
    @Value("${jwt.expiration:86400000}")
    private Long jwtExpiration;
    
    private static final String TOKEN_BLACKLIST_PREFIX = "blacklist:";

    public UserDTO getUserById(Long userId) {
        log.info("Fetching user by ID: {}", userId);
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new AuthenticationException("User not found"));
        
        return convertToDTO(user);
    }

    @Transactional
    public JwtAuthResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        log.info("Attempting to register user with email: {}", request.getEmail());
        
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AuthenticationException("Email already registered");
        }
        
        User user = User.builder()
            .email(request.getEmail())
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .firstName(request.getFirstName())
            .lastName(request.getLastName())
            .phone(request.getPhone())
            .isActive(true)
            .build();
        
        Role userRole = roleRepository.findByName(Role.RoleType.ROLE_USER.name())
            .orElseGet(() -> {
                Role newRole = Role.builder()
                    .name(Role.RoleType.ROLE_USER.name())
                    .build();
                return roleRepository.save(newRole);
            });
        
        user.addRole(userRole);
        user = userRepository.save(user);
        
        Set<String> roles = user.getRoles().stream()
            .map(Role::getName)
            .collect(Collectors.toSet());
        
        String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail(), roles);
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getEmail());
        
        log.info("Successfully registered user: {}", user.getEmail());
        
        return JwtAuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .user(convertToDTO(user))
            .message("Registration successful")
            .expiresAt(LocalDateTime.now().plusSeconds(jwtExpiration / 1000))
            .build();
    }
    
    @Transactional
    public JwtAuthResponse login(LoginRequest request, HttpServletRequest httpRequest) {
        log.info("Attempting login for user: {}", request.getEmail());
        
        User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new AuthenticationException("Invalid email or password"));
        
        if (!user.getIsActive()) {
            throw new AuthenticationException("Account is disabled");
        }
        
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AuthenticationException("Invalid email or password");
        }
        
        Set<String> roles = user.getRoles().stream()
            .map(Role::getName)
            .collect(Collectors.toSet());
        
        String accessToken = jwtUtil.generateToken(user.getId(), user.getEmail(), roles);
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getEmail());
        
        log.info("Successfully logged in user: {}", user.getEmail());
        
        return JwtAuthResponse.builder()
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .user(convertToDTO(user))
            .message("Login successful")
            .expiresAt(LocalDateTime.now().plusSeconds(jwtExpiration / 1000))
            .build();
    }
    
    public JwtAuthResponse refreshToken(String refreshToken) {
        log.info("Refreshing token");
        
        if (!jwtUtil.validateToken(refreshToken)) {
            throw new AuthenticationException("Invalid or expired refresh token");
        }
        
        if (isTokenBlacklisted(refreshToken)) {
            throw new AuthenticationException("Token has been revoked");
        }
        
        String email = jwtUtil.extractEmail(refreshToken);
        Long userId = jwtUtil.extractUserId(refreshToken);
        
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new AuthenticationException("User not found"));
        
        if (!user.getIsActive()) {
            throw new AuthenticationException("Account is disabled");
        }
        
        Set<String> roles = user.getRoles().stream()
            .map(Role::getName)
            .collect(Collectors.toSet());
        
        String newAccessToken = jwtUtil.generateToken(userId, email, roles);
        
        return JwtAuthResponse.builder()
            .accessToken(newAccessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .user(convertToDTO(user))
            .message("Token refreshed successfully")
            .expiresAt(LocalDateTime.now().plusSeconds(jwtExpiration / 1000))
            .build();
    }
    
    public void logout(String token) {
        log.info("Logging out token");
        blacklistToken(token);
    }
    
    public UserDTO getCurrentUser(String token) {
        if (!jwtUtil.validateToken(token)) {
            throw new AuthenticationException("Invalid or expired token");
        }
        
        if (isTokenBlacklisted(token)) {
            throw new AuthenticationException("Token has been revoked");
        }
        
        String email = jwtUtil.extractEmail(token);
        
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new AuthenticationException("User not found"));
        
        return convertToDTO(user);
    }
    
    private void blacklistToken(String token) {
        try {
            Long expirationTime = jwtUtil.extractExpiration(token).getTime() - System.currentTimeMillis();
            if (expirationTime > 0) {
                redisTemplate.opsForValue().set(
                    TOKEN_BLACKLIST_PREFIX + token,
                    "blacklisted",
                    expirationTime,
                    TimeUnit.MILLISECONDS
                );
            }
        } catch (Exception e) {
            log.error("Failed to blacklist token", e);
        }
    }
    
    private boolean isTokenBlacklisted(String token) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(TOKEN_BLACKLIST_PREFIX + token));
        } catch (Exception e) {
            log.error("Failed to check token blacklist", e);
            return false;
        }
    }
    
    private UserDTO convertToDTO(User user) {
        return UserDTO.builder()
            .id(user.getId())
            .email(user.getEmail())
            .firstName(user.getFirstName())
            .lastName(user.getLastName())
            .phone(user.getPhone())
            .roles(user.getRoles().stream()
                .map(Role::getName)
                .collect(Collectors.toSet()))
            .createdAt(user.getCreatedAt())
            .build();
    }
}