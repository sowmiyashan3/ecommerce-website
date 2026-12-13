package com.mart_clone.order_service;

import com.mart_clone.order_service.service.EventPublisher;
import com.mart_clone.order_service.service.LoggingEventPublisher;
import com.mart_clone.order_service.service.SnsEventPublisher;
import com.mart_clone.order_service.service.SqsEventPublisher;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks which publisher Spring picks for each configuration. No AWS calls are made. */
class EventPublisherSelectionTest {

    @Nested
    @SpringBootTest
    @ActiveProfiles("test")
    class Locally {
        @Autowired
        EventPublisher publisher;

        @Test
        void onlyLogs() {
            assertThat(publisher).isInstanceOf(LoggingEventPublisher.class);
        }
    }

    @Nested
    @SpringBootTest(properties = {"app.aws.enabled=true", "app.aws.region=us-east-1",
        "app.aws.sns.order-placed-topic-arn=arn:aws:sns:us-east-1:123456789012:ecommerce-order-placed"})
    @ActiveProfiles("test")
    class WithTopic {
        @Autowired
        EventPublisher publisher;

        @Test
        void usesSns() {
            assertThat(publisher).isInstanceOf(SnsEventPublisher.class);
        }
    }

    @Nested
    @SpringBootTest(properties = {"app.aws.enabled=true", "app.aws.region=us-east-1",
        "app.aws.sqs.order-created-queue-url=https://sqs.us-east-1.amazonaws.com/123456789012/orders"})
    @ActiveProfiles("test")
    class WithQueueOnly {
        @Autowired
        EventPublisher publisher;

        @Test
        void usesSqs() {
            assertThat(publisher).isInstanceOf(SqsEventPublisher.class);
        }
    }
}
