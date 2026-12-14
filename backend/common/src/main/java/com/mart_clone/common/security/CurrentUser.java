package com.mart_clone.common.security;

import com.mart_clone.common.web.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Objects;
import java.util.Optional;

// Helpers for the logged in user
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<AuthenticatedUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public static AuthenticatedUser get() {
        return find().orElseThrow(() -> ApiException.unauthorized("Login required"));
    }

    public static Long id() {
        return get().userId();
    }

    // 403 unless it's the same user (admins can access anyone)
    public static AuthenticatedUser requireSelf(Long userId) {
        AuthenticatedUser user = get();
        if (!Objects.equals(user.userId(), userId) && !user.isAdmin()) {
            throw ApiException.forbidden("You can only access your own data");
        }
        return user;
    }
}
