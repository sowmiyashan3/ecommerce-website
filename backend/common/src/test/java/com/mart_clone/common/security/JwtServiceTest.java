package com.mart_clone.common.security;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";

    private JwtService service(String secret) {
        JwtProperties props = new JwtProperties();
        props.setSecret(secret);
        return new JwtService(props);
    }

    @Test
    void roundTripKeepsUserIdEmailAndRoles() {
        JwtService jwt = service(SECRET);
        String token = jwt.createAccessToken(42L, "a@b.com", Set.of("ROLE_USER", "ROLE_ADMIN"));

        AuthenticatedUser user = jwt.parseAccessToken(token);

        assertThat(user.userId()).isEqualTo(42L);
        assertThat(user.email()).isEqualTo("a@b.com");
        assertThat(user.roles()).containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
        assertThat(user.isAdmin()).isTrue();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = service("another-secret-another-secret-another-1").createAccessToken(1L, "a@b.com", List.of());
        assertThatThrownBy(() -> service(SECRET).parseAccessToken(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithoutAccessTypeIsRejected() {
        String refreshLike = Jwts.builder()
            .issuer("thangamart-auth").subject("1").claim("type", "refresh")
            .expiration(new Date(System.currentTimeMillis() + 60_000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
            .compact();
        assertThatThrownBy(() -> service(SECRET).parseAccessToken(refreshLike)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortOrMissingSecretFailsFast() {
        assertThatThrownBy(() -> service(null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service("too-short")).isInstanceOf(IllegalStateException.class);
    }
}
