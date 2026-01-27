package com.mart_clone.user_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import com.mart_clone.user_service.filter.JwtAuthenticationFilter;
import org.springframework.http.HttpMethod;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        System.out.println("Security configuration loading...");
        http
            .csrf(csrf -> csrf.disable()) 
            //.cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/actuator/**",
                    "/health"
                ).permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll() // Allow preflight
                .anyRequest().authenticated() 
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // @Bean
    // public CorsConfigurationSource corsConfigurationSource() {
    //     CorsConfiguration config = new CorsConfiguration();
        
    //     // Allow specific origins
    //     config.setAllowedOrigins(Arrays.asList(
    //         "https://www.thangamart.co.in",
    //         "http://localhost:3000"
    //     ));
        
    //     // Allow all HTTP methods
    //     config.setAllowedMethods(Arrays.asList(
    //         "GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"
    //     ));
        
    //     // Allow all headers (REMOVE "Access-Control-Allow-Origin" - it's a response header!)
    //     config.setAllowedHeaders(Arrays.asList(
    //         "Authorization",
    //         "Content-Type",
    //         "X-Requested-With",
    //         "Accept",
    //         "Origin",
    //         "Access-Control-Request-Method",
    //         "Access-Control-Request-Headers"
    //     ));
        
    //     // Expose these headers to the client
    //     config.setExposedHeaders(Arrays.asList(
    //         "Access-Control-Allow-Origin",
    //         "Access-Control-Allow-Credentials"
    //     ));
        
    //     config.setAllowCredentials(true);
        
    //     // Cache preflight response for 1 hour
    //     config.setMaxAge(3600L);

    //     UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    //     source.registerCorsConfiguration("/**", config);
    //     return source;
    // }
}