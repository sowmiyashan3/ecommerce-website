package com.mart_clone.common.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * JWT settings shared by every service. Every service must be given the SAME secret
 * (env var JWT_SECRET, e.g. from AWS Secrets Manager in the ECS task definition).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** HMAC-SHA256 secret, at least 32 characters. No default on purpose. */
    private String secret;

    /** Value of the "iss" claim. Tokens from any other issuer are rejected. */
    private String issuer = "thangamart-auth";

    /** How long an access token lives. Kept short because refresh tokens renew it. */
    private Duration accessTokenTtl = Duration.ofMinutes(15);
}
