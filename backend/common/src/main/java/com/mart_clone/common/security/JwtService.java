package com.mart_clone.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Creates and verifies access tokens. The auth service creates them; every other
 * service only verifies them, using the same shared secret.
 */
public class JwtService {

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_TYPE = "type";
    public static final String TYPE_ACCESS = "access";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        String secret = properties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                "JWT secret is not set. Set the JWT_SECRET environment variable (same value in every service).");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters long.");
        }
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createAccessToken(Long userId, String email, Collection<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
            .id(UUID.randomUUID().toString())
            .issuer(properties.getIssuer())
            .subject(String.valueOf(userId))
            .claim(CLAIM_EMAIL, email)
            .claim(CLAIM_ROLES, List.copyOf(roles))
            .claim(CLAIM_TYPE, TYPE_ACCESS)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(properties.getAccessTokenTtl())))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public Instant accessTokenExpiry() {
        return Instant.now().plus(properties.getAccessTokenTtl());
    }

    /**
     * Verifies signature, expiry, issuer and token type.
     *
     * @throws JwtException if the token is not a valid access token
     */
    public AuthenticatedUser parseAccessToken(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(key)
            .requireIssuer(properties.getIssuer())
            .require(CLAIM_TYPE, TYPE_ACCESS)
            .build()
            .parseSignedClaims(token)
            .getPayload();

        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new JwtException("Token subject is not a user id");
        }

        // Roles come back from JSON as a List, never a Set (this was the original login bug).
        Set<String> roles = new LinkedHashSet<>();
        Object rawRoles = claims.get(CLAIM_ROLES);
        if (rawRoles instanceof Collection<?> collection) {
            collection.forEach(r -> roles.add(String.valueOf(r)));
        }

        return new AuthenticatedUser(userId, claims.get(CLAIM_EMAIL, String.class), Set.copyOf(roles));
    }
}
