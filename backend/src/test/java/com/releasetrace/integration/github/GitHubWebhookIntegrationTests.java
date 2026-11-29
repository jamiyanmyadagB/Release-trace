package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
        "release-trace.jwt.secret=ZGV2LW9ubHktY2hhbmdlLW1lLWZvci1yZWFsLXVzZS1jcmVkZW50aWFsLTIwMjY=",
        "release-trace.webhook.github-secret=local-test-webhook-secret",
        "release-trace.webhook.gitlab-token=local-test-gitlab-token",
        "spring.rabbitmq.dynamic=false"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class GitHubWebhookIntegrationTests {
    private static final String SECRET = "local-test-webhook-secret";

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbcTemplate;
    @MockBean RabbitTemplate rabbitTemplate;

    @BeforeEach
    void clearWebhookEvents() {
        jdbcTemplate.update("DELETE FROM webhook_events");
        org.mockito.Mockito.reset(rabbitTemplate);
    }

    @Test
    void validSignatureIsAcceptedAndRawPayloadIsPublishedOnce() throws Exception {
        String deliveryId = "delivery-101";
        byte[] body = "{\"ref\":\"refs/heads/main\",\"repository\":{\"full_name\":\"northstar/api\"}}"
                .getBytes(StandardCharsets.UTF_8);

        send(deliveryId, "push", body, sign(body)).andExpect(status().isAccepted());

        assertEquals(1, countDelivery(deliveryId));
        org.mockito.ArgumentCaptor<Message> message = org.mockito.ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate, times(1)).send(eq("releasetrace.events"), eq("webhook.github.push"), message.capture());
        assertArrayEquals(body, message.getValue().getBody());
    }

    @Test
    void duplicateDeliveryCreatesNoNewRowAndIsNotPublishedAgain() throws Exception {
        String deliveryId = "delivery-duplicate";
        byte[] body = "{\"action\":\"synchronize\"}".getBytes(StandardCharsets.UTF_8);
        String signature = sign(body);

        send(deliveryId, "pull_request", body, signature).andExpect(status().isAccepted());
        send(deliveryId, "pull_request", body, signature).andExpect(status().isAccepted());

        assertEquals(1, countDelivery(deliveryId));
        verify(rabbitTemplate, times(1)).send(eq("releasetrace.events"), eq("webhook.github.pull_request"), any(Message.class));
    }

    @Test
    void tamperedPayloadIsRejectedWithoutPersistenceOrPublish() throws Exception {
        String deliveryId = "delivery-tampered";
        byte[] signedBody = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        byte[] tamperedBody = "{\"action\":\"closed\"}".getBytes(StandardCharsets.UTF_8);

        send(deliveryId, "pull_request", tamperedBody, sign(signedBody))
                .andExpect(status().isUnauthorized());

        assertEquals(0, countDelivery(deliveryId));
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void gitlabPipelineHookIsTokenVerifiedDeduplicatedAndPublished() throws Exception {
        String deliveryId = "gitlab-delivery-101";
        byte[] body = ("{\"object_kind\":\"pipeline\",\"project\":{\"path_with_namespace\":\"northstar/api\"},"
                + "\"object_attributes\":{\"id\":42,\"status\":\"success\",\"ref\":\"main\",\"sha\":\""
                + "0123456789abcdef0123456789abcdef01234567\"}}")
                .getBytes(StandardCharsets.UTF_8);

        sendGitlab(deliveryId, "Pipeline Hook", body, "local-test-gitlab-token")
                .andExpect(status().isAccepted());
        sendGitlab(deliveryId, "Pipeline Hook", body, "local-test-gitlab-token")
                .andExpect(status().isAccepted());

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM webhook_events WHERE provider = 'gitlab' AND delivery_id = ?",
                Integer.class, deliveryId));
        org.mockito.ArgumentCaptor<Message> message = org.mockito.ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate, times(1)).send(eq("releasetrace.events"),
                eq("webhook.gitlab.pipeline"), message.capture());
        assertArrayEquals(body, message.getValue().getBody());
    }

    @Test
    void gitlabInvalidTokenIsRejectedBeforePersistenceOrPublish() throws Exception {
        String deliveryId = "gitlab-delivery-invalid-token";
        byte[] body = "{\"object_kind\":\"push\"}".getBytes(StandardCharsets.UTF_8);

        sendGitlab(deliveryId, "Push Hook", body, "wrong-token")
                .andExpect(status().isUnauthorized());

        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM webhook_events WHERE provider = 'gitlab' AND delivery_id = ?",
                Integer.class, deliveryId));
        verifyNoInteractions(rabbitTemplate);
    }

    private org.springframework.test.web.servlet.ResultActions send(
            String deliveryId, String eventType, byte[] body, String signature) throws Exception {
        return mockMvc.perform(post("/api/v1/webhooks/github")
                .header("X-Hub-Signature-256", signature)
                .header("X-GitHub-Delivery", deliveryId)
                .header("X-GitHub-Event", eventType)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private org.springframework.test.web.servlet.ResultActions sendGitlab(
            String deliveryId, String eventType, byte[] body, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/webhooks/gitlab")
                .header("X-Gitlab-Token", token)
                .header("X-Gitlab-Event-UUID", deliveryId)
                .header("X-Gitlab-Event", eventType)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private int countDelivery(String deliveryId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM webhook_events WHERE provider = 'github' AND delivery_id = ?",
                Integer.class, deliveryId);
    }

    private static String sign(byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }
}
