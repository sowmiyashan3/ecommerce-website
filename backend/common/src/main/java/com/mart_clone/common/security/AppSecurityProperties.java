package com.mart_clone.common.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

// Security settings for each service
@Getter
@Setter
@ConfigurationProperties(prefix = "app.security")
public class AppSecurityProperties {

    /** Paths anyone may call with any HTTP method. */
    private List<String> publicPaths = new ArrayList<>();

    // Paths anyone can GET
    private List<String> publicGetPaths = new ArrayList<>();

    /** Browser origins allowed to call the API (CORS). Never "*". */
    private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000"));
}
