package com.mart_clone.auth_service.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    /** How long a refresh token (the "stay logged in" cookie) lives. */
    private Duration refreshTokenTtl = Duration.ofDays(7);

    /** Emails that get ROLE_ADMIN when they register (comma separated in ADMIN_EMAILS). */
    private List<String> adminEmails = new ArrayList<>();

    private Cookie cookie = new Cookie();

    @Getter
    @Setter
    public static class Cookie {
        private String name = "refresh_token";
        /** Only sent to auth endpoints, never to other services. */
        private String path = "/api/auth";
        /** Must be true in production (HTTPS). */
        private boolean secure = true;
        /** "Strict" when the site and API share a domain (www. and api.); "None" if they don't. */
        private String sameSite = "Strict";
        /** Optional cookie domain, e.g. "thangamart.co.in". Empty means the API host only. */
        private String domain;
    }
}
