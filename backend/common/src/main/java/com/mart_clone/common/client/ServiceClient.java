package com.mart_clone.common.client;

import com.mart_clone.common.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.function.Function;

/**
 * How services talk to each other synchronously (the answer to "how do I send info
 * from one service to another").
 *
 * <ul>
 *   <li>Calls go over HTTP to the other service's URL from {@link ServicesProperties}.</li>
 *   <li>The caller's "Authorization: Bearer ..." header is forwarded, so the other
 *       service sees the same logged-in user and runs its own checks.</li>
 *   <li>Errors from the other service become an {@link ApiException} with the same status.</li>
 * </ul>
 *
 * Use events (SQS) instead when the caller doesn't need an answer right away,
 * e.g. "order created" or "payment completed".
 */
@Slf4j
public class ServiceClient {

    private final RestClient restClient;
    private final ServicesProperties properties;

    public ServiceClient(RestClient.Builder builder, ServicesProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) properties.getConnectTimeout().toMillis());
        factory.setReadTimeout((int) properties.getReadTimeout().toMillis());
        this.restClient = builder.requestFactory(factory).build();
        this.properties = properties;
    }

    public <T> T get(String service, String path, Class<T> type) {
        return call(service, path, spec -> spec.get().uri(url(service, path)), type);
    }

    public <T> T get(String service, String path, ParameterizedTypeReference<T> type) {
        try {
            return restClient.get().uri(url(service, path)).headers(this::forwardAuth).retrieve().body(type);
        } catch (RestClientResponseException e) {
            throw translate(service, path, e);
        } catch (ResourceAccessException e) {
            throw unavailable(service, e);
        }
    }

    public <T> T post(String service, String path, Object body, Class<T> type) {
        return call(service, path, spec -> spec.post().uri(url(service, path)).body(body), type);
    }

    /** Calls an /internal/ endpoint of another service, proving who we are with the internal key. */
    public <T> T postInternal(String service, String path, Object body, Class<T> type) {
        String key = properties.getInternalApiKey();
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("INTERNAL_API_KEY is not set");
        }
        return call(service, path, spec -> spec.post().uri(url(service, path))
            .header(InternalAuth.HEADER, key).body(body), type);
    }

    public void delete(String service, String path) {
        call(service, path, spec -> spec.delete().uri(url(service, path)), Void.class);
    }

    private <T> T call(String service, String path,
                       Function<RestClient, RestClient.RequestHeadersSpec<?>> request, Class<T> type) {
        try {
            return request.apply(restClient).headers(this::forwardAuth).retrieve().body(type);
        } catch (RestClientResponseException e) {
            throw translate(service, path, e);
        } catch (ResourceAccessException e) {
            throw unavailable(service, e);
        }
    }

    private String url(String service, String path) {
        return properties.url(service) + (path.startsWith("/") ? path : "/" + path);
    }

    /** Copies the incoming request's bearer token onto the outgoing call. */
    private void forwardAuth(HttpHeaders headers) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            String auth = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (auth != null) {
                headers.set(HttpHeaders.AUTHORIZATION, auth);
            }
        }
    }

    private ApiException translate(String service, String path, RestClientResponseException e) {
        HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
        log.warn("{} {} returned {}", service, path, e.getStatusCode());
        if (status == null || status.is5xxServerError()) {
            return new ApiException(HttpStatus.BAD_GATEWAY, service + " service failed");
        }
        return new ApiException(status, service + " service: " + status.getReasonPhrase());
    }

    private ApiException unavailable(String service, Exception e) {
        log.error("Could not reach {} service: {}", service, e.getMessage());
        return ApiException.unavailable(service + " service is unavailable");
    }
}
