package com.mart_clone.auth_service.service;

import com.mart_clone.auth_service.config.AuthProperties;
import com.mart_clone.auth_service.dto.AuthResponse;
import com.mart_clone.auth_service.dto.LoginRequest;
import com.mart_clone.auth_service.dto.RegisterRequest;
import com.mart_clone.auth_service.dto.UserDTO;
import com.mart_clone.auth_service.model.Role;
import com.mart_clone.auth_service.model.User;
import com.mart_clone.auth_service.repository.RoleRepository;
import com.mart_clone.auth_service.repository.UserRepository;
import com.mart_clone.common.security.JwtService;
import com.mart_clone.common.web.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties properties;

    /** Result of a login: what goes in the body, plus the refresh token for the cookie. */
    public record LoginResult(AuthResponse response, String refreshToken) {
    }

    @Transactional
    public LoginResult register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Email already registered");
        }

        User user = User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(request.password()))
            .firstName(request.firstName().trim())
            .lastName(request.lastName().trim())
            .phone(request.phone())
            .isActive(true)
            .build();
        user.addRole(role(Role.USER));
        if (properties.getAdminEmails().stream().anyMatch(email::equalsIgnoreCase)) {
            user.addRole(role(Role.ADMIN));
        }
        user = userRepository.save(user);

        log.info("Registered user {}", user.getId());
        return issueTokens(user);
    }

    @Transactional
    public LoginResult login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
            .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
            .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw ApiException.forbidden("Account is disabled");
        }
        return issueTokens(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw ApiException.unauthorized("Not logged in");
        }
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        User user = rotation.user();
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw ApiException.forbidden("Account is disabled");
        }
        String accessToken = jwtService.createAccessToken(user.getId(), user.getEmail(), roleNames(user));
        return new LoginResult(AuthResponse.bearer(accessToken, jwtService.accessTokenExpiry(), toDto(user)),
            rotation.refreshToken());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenService.revoke(refreshToken);
        }
    }

    @Transactional(readOnly = true)
    public UserDTO getUser(Long userId) {
        return userRepository.findById(userId)
            .map(this::toDto)
            .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private LoginResult issueTokens(User user) {
        String accessToken = jwtService.createAccessToken(user.getId(), user.getEmail(), roleNames(user));
        String refreshToken = refreshTokenService.issue(user);
        return new LoginResult(AuthResponse.bearer(accessToken, jwtService.accessTokenExpiry(), toDto(user)),
            refreshToken);
    }

    private Role role(String name) {
        return roleRepository.findByName(name)
            .orElseGet(() -> roleRepository.save(Role.builder().name(name).build()));
    }

    private static Set<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
    }

    private UserDTO toDto(User user) {
        return new UserDTO(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
            user.getPhone(), roleNames(user), user.getCreatedAt());
    }
}
