package com.mart_clone.cart_service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

// Metrics on the management port without a token, not on the app port
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "management.endpoints.web.exposure.include=health,prometheus"
})
@AutoConfigureObservability // tests switch metrics export off by default
@ActiveProfiles("test")
class MetricsEndpointTest {

    @LocalServerPort
    int appPort;

    @LocalManagementPort
    int managementPort;

    @Autowired
    TestRestTemplate rest;

    @Test
    void prometheusMetricsOnManagementPortWithoutToken() {
        ResponseEntity<String> res = rest.getForEntity(
                "http://localhost:" + managementPort + "/actuator/prometheus", String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).contains("jvm_memory_used_bytes");
    }

    @Test
    void metricsNotOnPublicAppPort() {
        ResponseEntity<String> res = rest.getForEntity(
                "http://localhost:" + appPort + "/api/cart/actuator/prometheus", String.class);
        assertThat(res.getStatusCode().is2xxSuccessful()).isFalse();
    }
}
