package com.mart_clone.payment_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/** Only created when AWS_ENABLED=true. Credentials come from the ECS task role. */
@Configuration
@ConditionalOnProperty(name = "app.aws.enabled", havingValue = "true")
public class AwsConfig {

    @Bean
    public SqsClient sqsClient(@Value("${app.aws.region}") String region) {
        return SqsClient.builder().region(Region.of(region)).build();
    }
}
