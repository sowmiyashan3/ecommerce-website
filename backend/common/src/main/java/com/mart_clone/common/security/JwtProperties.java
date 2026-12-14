package com.mart_clone.common.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// JWT settings, same secret in every service
@Getter
@Setter
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** HMAC-SHA256 secret, at least 32 characters. No default on purpose. */
    private String secret;

    /** Value of the "iss" claim. Tokens from any other issuer are rejected. */
    private String issuer = "thangamart-auth";

    // Access token lifetime
    private Duration accessTokenTtl = Duration.ofMinutes(15);
}
