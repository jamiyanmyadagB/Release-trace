package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

class WebhookEventWorkerTest {
    @Test
    void validObjectPayloadIsMarkedProcessed() throws IOException {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        WebhookReleaseAutomation automation = mock(WebhookReleaseAutomation.class);
        WebhookEventWorker worker = new WebhookEventWorker(new ObjectMapper(), repository, automation);
        UUID eventId = UUID.randomUUID();

        assertDoesNotThrow(() -> worker.consume(message(eventId, "{\"action\":\"opened\"}")));
        verify(repository).markProcessed(eventId);
        verify(automation).handle(eq("pull_request"), any(byte[].class));
    }

    @Test
    void malformedPayloadRaisesAnErrorForRetryAndDeadLetterHandling() {
        WebhookEventRepository repository = mock(WebhookEventRepository.class);
        WebhookReleaseAutomation automation = mock(WebhookReleaseAutomation.class);
        WebhookEventWorker worker = new WebhookEventWorker(new ObjectMapper(), repository, automation);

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
