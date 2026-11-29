package com.releasetrace.integration.github;

import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebhookMessagingConfiguration {
    public static final String EXCHANGE = "releasetrace.events";
    public static final String EVIDENCE_QUEUE = "evidence.collection.queue";
    public static final String EVIDENCE_DLQ = "evidence.collection.dlq";

    @Bean
    TopicExchange releaseTraceEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue evidenceCollectionQueue() {
        return new Queue(EVIDENCE_QUEUE, true, false, false, Map.of(
                "x-dead-letter-exchange", "",
                "x-dead-letter-routing-key", EVIDENCE_DLQ));
    }

    @Bean
    Queue evidenceCollectionDeadLetterQueue() {
        return new Queue(EVIDENCE_DLQ, true);
    }

    @Bean
    Binding githubWebhookBinding(@Qualifier("evidenceCollectionQueue") Queue evidenceCollectionQueue,
                                 TopicExchange releaseTraceEventsExchange) {
        return BindingBuilder.bind(evidenceCollectionQueue)
                .to(releaseTraceEventsExchange).with("webhook.github.#");
    }
}
