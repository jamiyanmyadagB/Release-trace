package com.releasetrace.integration.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.UUID;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
public class WebhookEventWorker {
    private final ObjectMapper objectMapper;
    private final WebhookEventRepository eventRepository;
    private final WebhookReleaseAutomation automation;

    public WebhookEventWorker(ObjectMapper objectMapper, WebhookEventRepository eventRepository,
                              WebhookReleaseAutomation automation) {
        this.objectMapper = objectMapper;
        this.eventRepository = eventRepository;
        this.automation = automation;
    }

    @RabbitListener(queues = WebhookMessagingConfiguration.EVIDENCE_QUEUE,
            containerFactory = "evidenceListenerContainerFactory")
    public void consume(Message message) throws IOException {
        String messageId = message.getMessageProperties().getMessageId();
        Object eventType = message.getMessageProperties().getHeaders().get("eventType");
        if (messageId == null || !(eventType instanceof String type) || type.isBlank()) {
            throw new IllegalArgumentException("Webhook message is missing its event identity headers");
        }
        UUID eventId;
        try {
            eventId = UUID.fromString(messageId);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Webhook message has an invalid event ID", exception);
        }
        JsonNode payload = objectMapper.readTree(message.getBody());
        if (payload == null || !payload.isObject()) {
            throw new IllegalArgumentException("Webhook payload must be a JSON object");
        }
        eventRepository.markProcessed(eventId);
        automation.handle(type, message.getBody());
    }
}
