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
        return accept("github", deliveryId, eventType, rawPayload);
    }

    @Transactional
    public boolean accept(String provider, String deliveryId, String eventType, byte[] rawPayload) {
        if (provider == null || !provider.matches("[a-z0-9-]{1,32}")
                || deliveryId == null || deliveryId.isBlank() || deliveryId.length() > 128
                || eventType == null || !eventType.matches("[A-Za-z0-9_.-]{1,64}")
                || rawPayload == null || rawPayload.length == 0) {
            throw new IllegalArgumentException("Webhook event identity and payload are invalid");
        }
        UUID eventId = UUID.nameUUIDFromBytes(
                (provider + ":" + deliveryId).getBytes(StandardCharsets.UTF_8));
        boolean inserted = eventRepository.insertIfAbsent(eventId, provider, deliveryId, eventType, rawPayload);
        if (!inserted) {
            return false;
        }

        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(eventId.toString());
        properties.setHeader("provider", provider);
        properties.setHeader("deliveryId", deliveryId);
        properties.setHeader("eventType", eventType);
        Message message = new Message(rawPayload.clone(), properties);
        try {
            String routingKey = "github".equals(provider)
                    ? ROUTING_KEY_PREFIX + eventType
                    : "webhook." + provider + "." + eventType;
            rabbitTemplate.send(EXCHANGE, routingKey, message);
            eventRepository.markQueued(eventId);
            return true;
        } catch (AmqpException exception) {
            throw new WebhookPublishException("Webhook event could not be queued", exception);
        }
    }
}
