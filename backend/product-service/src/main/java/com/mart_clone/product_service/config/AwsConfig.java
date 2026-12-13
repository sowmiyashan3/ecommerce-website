package com.mart_clone.product_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * AWS clients, only created when AWS_ENABLED=true (on ECS). Credentials come from the
 * ECS task role, never from code. Locally the app runs without AWS.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.aws.enabled", havingValue = "true")
public class AwsConfig {

    @Bean
    public SqsClient sqsClient(@Value("${app.aws.region}") String region) {
        return SqsClient.builder().region(Region.of(region)).build();
    }
}
