package com.mart_clone.common.security;

import java.util.Set;

// The logged in user from the token
public record AuthenticatedUser(Long userId, String email, Set<String> roles) {

    public boolean isAdmin() {
        return roles != null && roles.contains("ROLE_ADMIN");
    }
}
