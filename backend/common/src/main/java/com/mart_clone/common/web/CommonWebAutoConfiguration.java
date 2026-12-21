package com.mart_clone.common.web;

import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.client.ServicesProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

@AutoConfiguration
@EnableConfigurationProperties(ServicesProperties.class)
@Import(GlobalExceptionHandler.class)
public class CommonWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ServiceClient serviceClient(RestClient.Builder builder, ServicesProperties properties) {
        return new ServiceClient(builder, properties);
    }
}
