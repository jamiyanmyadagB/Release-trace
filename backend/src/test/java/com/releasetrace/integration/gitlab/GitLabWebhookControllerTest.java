package com.releasetrace.integration.gitlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.releasetrace.integration.github.WebhookIngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GitLabWebhookControllerTest {
    private GitLabTokenVerifier tokenVerifier;
    private WebhookIngestionService ingestionService;
    private GitLabWebhookController controller;

    @BeforeEach
    void setUp() {
        tokenVerifier = mock(GitLabTokenVerifier.class);
        ingestionService = mock(WebhookIngestionService.class);
        controller = new GitLabWebhookController(tokenVerifier, ingestionService, new ObjectMapper());
        when(tokenVerifier.isValid("accepted-token")).thenReturn(true);
        when(tokenVerifier.isValid("rejected-token")).thenReturn(false);
    }

    @Test
    void normalizesPipelineHookAndQueuesRawPayload() {
        byte[] payload = ("{\"object_kind\":\"pipeline\",\"project\":{\"path_with_namespace\":\"northstar/api\"},"
                + "\"object_attributes\":{\"id\":42,\"status\":\"success\",\"ref\":\"main\",\"sha\":\""
                + "0123456789abcdef0123456789abcdef01234567\"}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> response = controller.receive(
                "accepted-token", "delivery-100", "Pipeline Hook", payload);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(ingestionService).accept("gitlab", "delivery-100", "pipeline", payload);
    }

    @Test
    void normalizesPushAndMergeRequestHooks() {
        byte[] pushPayload = ("{\"object_kind\":\"push\",\"project\":{\"path_with_namespace\":\"northstar/api\"},"
                + "\"ref\":\"refs/heads/main\",\"after\":\"0123456789abcdef0123456789abcdef01234567\"}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] mergeRequestPayload = ("{\"object_kind\":\"merge_request\",\"project\":{\"path_with_namespace\":\"northstar/api\"},"
                + "\"object_attributes\":{\"iid\":27,\"action\":\"open\",\"last_commit\":{\"id\":"
                + "\"0123456789abcdef0123456789abcdef01234567\"}}}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> push = controller.receive(
                "accepted-token", "delivery-104", "Push Hook", pushPayload);
        ResponseEntity<Void> mergeRequest = controller.receive(
                "accepted-token", "delivery-105", "Merge Request Hook", mergeRequestPayload);

        assertEquals(HttpStatus.ACCEPTED, push.getStatusCode());
        assertEquals(HttpStatus.ACCEPTED, mergeRequest.getStatusCode());
        verify(ingestionService).accept("gitlab", "delivery-104", "push", pushPayload);
        verify(ingestionService).accept("gitlab", "delivery-105", "merge_request", mergeRequestPayload);
    }

    @Test
    void acceptsOnlyTheThreeSupportedEventTypes() {
        byte[] payload = "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> response = controller.receive(
                "accepted-token", "delivery-101", "Job Hook", payload);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(ingestionService, never()).accept("gitlab", "delivery-101", "push", payload);
    }

    @Test
    void rejectsInvalidTokenAndMalformedJsonBeforePublishing() {
        byte[] payload = "{not-json".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> unauthorized = controller.receive(
                "rejected-token", "delivery-102", "Push Hook", payload);
        ResponseEntity<Void> badJson = controller.receive(
                "accepted-token", "delivery-103", "Push Hook", payload);

        assertEquals(HttpStatus.UNAUTHORIZED, unauthorized.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, badJson.getStatusCode());
        verify(ingestionService, never()).accept("gitlab", "delivery-102", "push", payload);
        verify(ingestionService, never()).accept("gitlab", "delivery-103", "push", payload);
    }

    @Test
    void rejectsHeaderAndPayloadEventKindMismatch() {
        byte[] payload = "{\"object_kind\":\"push\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> response = controller.receive(
                "accepted-token", "delivery-106", "Pipeline Hook", payload);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(ingestionService, never()).accept("gitlab", "delivery-106", "pipeline", payload);
    }

    @Test
    void rejectsEventShellWithoutRequiredProviderFields() {
        byte[] payload = "{\"object_kind\":\"pipeline\",\"project\":{\"path_with_namespace\":\"northstar/api\"}}"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);

        ResponseEntity<Void> response = controller.receive(
                "accepted-token", "delivery-107", "Pipeline Hook", payload);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(ingestionService, never()).accept("gitlab", "delivery-107", "pipeline", payload);
    }
}
