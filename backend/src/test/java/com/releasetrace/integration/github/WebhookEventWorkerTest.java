package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

class WebhookEventWorkerTest {
    @Test
    void validObjectPayloadIsMarkedProcessed() {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        WebhookEventWorker worker = new WebhookEventWorker(new ObjectMapper(), repository);
        UUID eventId = UUID.randomUUID();

        assertDoesNotThrow(() -> worker.consume(message(eventId, "{\"action\":\"opened\"}")));
        verify(repository).markProcessed(eventId);
    }

    @Test
    void malformedPayloadRaisesAnErrorForRetryAndDeadLetterHandling() {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        WebhookEventWorker worker = new WebhookEventWorker(new ObjectMapper(), repository);

        assertThrows(IOException.class, () -> worker.consume(message(UUID.randomUUID(), "{invalid")));
        verifyNoInteractions(repository);
    }

    private static Message message(UUID id, String body) {
        MessageProperties properties = new MessageProperties();
        properties.setMessageId(id.toString());
        properties.setHeader("eventType", "pull_request");
        return new Message(body.getBytes(StandardCharsets.UTF_8), properties);
    }
}
