package com.mart_clone.common.client;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Base URLs of the other services, e.g.
 * <pre>
 * app.services.urls.product=http://internal-alb.example.com/api/products
 * </pre>
 * On ECS point every URL at the INTERNAL load balancer (same path rules as the public one).
 * Locally the defaults below point at each service's own port.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.services")
public class ServicesProperties {

    private Map<String, String> urls = new HashMap<>(Map.of(
        "auth", "http://localhost:8081/api/auth",
        "user", "http://localhost:8082/api/users",
        "product", "http://localhost:8083/api/products",
        "cart", "http://localhost:8084/api/cart",
        "order", "http://localhost:8085/api/orders",
        "payment", "http://localhost:8086/api/payments",
        "chat", "http://localhost:8087/api/chat"
    ));

    /**
     * Shared key for service-to-service-only endpoints (paths under /internal/).
     * Set INTERNAL_API_KEY to the same random value in every service, and do NOT
     * route paths containing /internal/ on the public load balancer.
     */
    private String internalApiKey;

    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration readTimeout = Duration.ofSeconds(10);

    public String url(String service) {
        String url = urls.get(service);
        if (url == null) {
            throw new IllegalStateException("No URL configured for service '" + service
                + "'. Set app.services.urls." + service);
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
