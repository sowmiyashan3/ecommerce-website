package com.mart_clone.payment_service.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;
import software.amazon.awssdk.services.secretsmanager.model.GetSecretValueRequest;

import java.util.HashMap;
import java.util.Map;

// On Lambda, load secrets from Secrets Manager into the usual env names
public class AwsSecretsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        String jwtArn = env.getProperty("JWT_SECRET_ARN");
        String internalKeyArn = env.getProperty("INTERNAL_API_KEY_ARN");
        String dbArn = env.getProperty("DB_SECRET_ARN");
        if (isBlank(jwtArn) && isBlank(internalKeyArn) && isBlank(dbArn)) {
            return;
        }

        Map<String, Object> values = new HashMap<>();
        // Region and credentials come from the Lambda environment automatically.
        try (SecretsManagerClient client = SecretsManagerClient.create()) {
            if (!isBlank(jwtArn)) {
                values.put("JWT_SECRET", read(client, jwtArn));
            }
            if (!isBlank(internalKeyArn)) {
                values.put("INTERNAL_API_KEY", read(client, internalKeyArn));
            }
            if (!isBlank(dbArn)) {
                // The RDS-managed secret is JSON: {"username": "...", "password": "..."}
                JsonNode db = new ObjectMapper().readTree(read(client, dbArn));
                values.put("DB_USERNAME", db.path("username").asText());
                values.put("DB_PASSWORD", db.path("password").asText());
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not load secrets from AWS Secrets Manager", e);
        }
        // addFirst = these win over anything else with the same name.
        env.getPropertySources().addFirst(new MapPropertySource("awsSecretsManager", values));
    }

    private static String read(SecretsManagerClient client, String arn) {
        return client.getSecretValue(GetSecretValueRequest.builder().secretId(arn).build()).secretString();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
