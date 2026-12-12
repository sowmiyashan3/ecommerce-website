package com.mart_clone.auth_service.service;

import com.mart_clone.auth_service.config.AuthProperties;
import com.mart_clone.auth_service.model.RefreshToken;
import com.mart_clone.auth_service.model.User;
import com.mart_clone.auth_service.repository.RefreshTokenRepository;
import com.mart_clone.common.web.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final AuthProperties properties;

    /** Creates a new refresh token for the user and returns the raw value (stored only as a hash). */
    @Transactional
    public String issue(User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repository.save(RefreshToken.builder()
            .tokenHash(hash(raw))
            .user(user)
            .expiresAt(Instant.now().plus(properties.getRefreshTokenTtl()))
            .build());
        return raw;
    }

    /**
     * Uses a refresh token once: it is revoked and a new one is issued.
     * If an already-used token shows up again it was probably stolen, so every
     * session of that user is ended.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Rotation rotate(String raw) {
        RefreshToken token = repository.findByTokenHash(hash(raw))
            .orElseThrow(() -> ApiException.unauthorized("Session expired, please log in again"));

        if (token.getRevokedAt() != null) {
            log.warn("Reused refresh token for user {}; revoking all sessions", token.getUser().getId());
            repository.revokeAllForUser(token.getUser().getId(), Instant.now());
            throw ApiException.unauthorized("Session expired, please log in again");
        }
        if (!token.isUsable()) {
            throw ApiException.unauthorized("Session expired, please log in again");
        }

        token.setRevokedAt(Instant.now());
        User user = token.getUser();
        return new Rotation(user, issue(user));
    }

    @Transactional
    public void revoke(String raw) {
        repository.findByTokenHash(hash(raw)).ifPresent(t -> {
            if (t.getRevokedAt() == null) {
                t.setRevokedAt(Instant.now());
            }
        });
    }

    public Duration ttl() {
        return properties.getRefreshTokenTtl();
    }

    /** Nightly clean-up of tokens that expired more than a day ago. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpired() {
        int removed = repository.deleteExpired(Instant.now().minus(Duration.ofDays(1)));
        if (removed > 0) {
            log.info("Removed {} expired refresh tokens", removed);
        }
    }

    private static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public record Rotation(User user, String refreshToken) {
    }
}
