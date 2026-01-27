package com.mart_clone.auth_service.config;

import com.mart_clone.auth_service.filter.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
            .cors() 
            .and()
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/login",
                    "/register",
                    "/validate",
                    "/refresh",
                    "/health"
                ).permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // @Bean
    // public CorsConfigurationSource corsConfigurationSource() {

    //     CorsConfiguration config = new CorsConfiguration();

    //     // 🔒 Allowed frontend origins (DO NOT use "*" in prod)
    //     config.setAllowedOrigins(List.of(
    //         "http://localhost:3000",          // React local
    //         "https://www.thangamart.co.in" // Prod frontend
    //     ));

    //     // Allowed HTTP methods
    //     config.setAllowedMethods(List.of(
    //         "GET", "POST", "PUT", "DELETE", "OPTIONS"
    //     ));

    //     // Allowed headers
    //     config.setAllowedHeaders(List.of(
    //         "Authorization",
    //         "Content-Type"
    //     ));

    //     // Expose Authorization header (important for JWT)
    //     config.setExposedHeaders(List.of(
    //         "Authorization"
    //     ));

    //     // Allow cookies / Authorization headers
    //     config.setAllowCredentials(true);

    //     // Cache preflight response
    //     config.setMaxAge(3600L);

    //     UrlBasedCorsConfigurationSource source =
    //             new UrlBasedCorsConfigurationSource();

    //     source.registerCorsConfiguration("/**", config);
    //     return source;
    // }

}
