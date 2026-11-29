package com.releasetrace.integration.github;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookIngestionService {
    static final String EXCHANGE = "releasetrace.events";
    static final String ROUTING_KEY_PREFIX = "webhook.github.";

    private final WebhookEventRepository eventRepository;
    private final RabbitTemplate rabbitTemplate;

    public WebhookIngestionService(WebhookEventRepository eventRepository, RabbitTemplate rabbitTemplate) {
        this.eventRepository = eventRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public boolean accept(String deliveryId, String eventType, byte[] rawPayload) {
        UUID eventId = UUID.nameUUIDFromBytes(
                ("github:" + deliveryId).getBytes(StandardCharsets.UTF_8));
        boolean inserted = eventRepository.insertIfAbsent(eventId, "github", deliveryId, eventType, rawPayload);
        if (!inserted) {
            return false;
        }

        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(eventId.toString());
        properties.setHeader("provider", "github");
        properties.setHeader("deliveryId", deliveryId);
        properties.setHeader("eventType", eventType);
        Message message = new Message(rawPayload.clone(), properties);
        try {
            rabbitTemplate.send(EXCHANGE, ROUTING_KEY_PREFIX + eventType, message);
            eventRepository.markQueued(eventId);
            return true;
        } catch (AmqpException exception) {
            throw new WebhookPublishException("Webhook event could not be queued", exception);
        }
    }
}
