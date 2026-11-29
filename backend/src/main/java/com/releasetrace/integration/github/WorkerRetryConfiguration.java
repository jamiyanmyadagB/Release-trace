package com.releasetrace.integration.github;

import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;

@Configuration
@Profile("worker")
public class WorkerRetryConfiguration {
    @Bean
    RetryOperationsInterceptor evidenceRetryInterceptor(JdbcTemplate jdbcTemplate) {
        MessageRecoverer recoverer = (Message message, Throwable cause) -> {
            String messageId = message.getMessageProperties().getMessageId();
            if (messageId != null) {
                try {
                    String summary = cause == null ? "Processing failed"
                            : cause.getClass().getSimpleName() + ": webhook processing failed";
                    jdbcTemplate.update("""
                            UPDATE webhook_events SET processing_status = 'DEAD_LETTERED', error_summary = ?
                            WHERE id = ? AND processing_status <> 'PROCESSED'
                            """, summary.length() > 500 ? summary.substring(0, 500) : summary,
                            UUID.fromString(messageId));
                } catch (IllegalArgumentException ignored) {
                    // A malformed message ID cannot be associated with a persisted webhook event.
                }
            }
            throw new AmqpRejectAndDontRequeueException("Webhook event exhausted its retry attempts", cause);
        };
        return RetryInterceptorBuilder.stateless()
                .maxAttempts(4)
                .backOffOptions(500, 2.0, 5_000)
                .recoverer(recoverer)
                .build();
    }

    @Bean
    SimpleRabbitListenerContainerFactory evidenceListenerContainerFactory(
            ConnectionFactory connectionFactory, RetryOperationsInterceptor evidenceRetryInterceptor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setAdviceChain(evidenceRetryInterceptor);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
