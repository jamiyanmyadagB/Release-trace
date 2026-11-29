package com.releasetrace.integration.gitlab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.releasetrace.integration.github.WebhookIngestionService;
import com.releasetrace.integration.github.WebhookPublishException;
import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/webhooks/gitlab")
public class GitLabWebhookController {
    private static final Pattern DELIVERY_ID = Pattern.compile("[A-Za-z0-9-]{1,128}");
    private static final Pattern COMMIT_SHA = Pattern.compile("(?i)(?:[0-9a-f]{40}|[0-9a-f]{64})");
    private static final Map<String, EventSpec> EVENT_TYPES = Map.of(
            "Push Hook", new EventSpec("push", "push"),
            "Merge Request Hook", new EventSpec("merge_request", "merge_request"),
            "Pipeline Hook", new EventSpec("pipeline", "pipeline"));

    private final GitLabTokenVerifier tokenVerifier;
    private final WebhookIngestionService ingestionService;
    private final ObjectMapper objectMapper;

    public GitLabWebhookController(GitLabTokenVerifier tokenVerifier,
                                   WebhookIngestionService ingestionService,
                                   ObjectMapper objectMapper) {
        this.tokenVerifier = tokenVerifier;
        this.ingestionService = ingestionService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> receive(
            @RequestHeader("X-Gitlab-Token") String token,
            @RequestHeader("X-Gitlab-Event-UUID") String deliveryId,
            @RequestHeader("X-Gitlab-Event") String providerEvent,
            @RequestBody byte[] rawPayload) {
        if (!tokenVerifier.isValid(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        EventSpec event = EVENT_TYPES.get(providerEvent);
        if (event == null || !DELIVERY_ID.matcher(deliveryId).matches() || rawPayload.length == 0) {
            return ResponseEntity.badRequest().build();
        }
        try {
            JsonNode payload = objectMapper.readTree(rawPayload);
            if (payload == null || !payload.isObject()
                    || !event.objectKind().equals(payload.path("object_kind").asText())
                    || !hasRequiredEventData(event.routingType(), payload)) {
                return ResponseEntity.badRequest().build();
            }
        } catch (IOException exception) {
            return ResponseEntity.badRequest().build();
        }
        ingestionService.accept("gitlab", deliveryId, event.routingType(), rawPayload);
        return ResponseEntity.accepted().build();
    }

    @ExceptionHandler(WebhookPublishException.class)
    public ResponseEntity<Void> publishFailed() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }

    private boolean hasRequiredEventData(String eventType, JsonNode payload) {
        if (!payload.path("project").path("path_with_namespace").isTextual()
                || payload.path("project").path("path_with_namespace").asText().isBlank()) {
            return false;
        }
        return switch (eventType) {
            case "push" -> payload.path("ref").isTextual()
                    && (COMMIT_SHA.matcher(payload.path("checkout_sha").asText()).matches()
                    || COMMIT_SHA.matcher(payload.path("after").asText()).matches());
            case "merge_request" -> payload.path("object_attributes").path("iid").canConvertToInt()
                    && payload.path("object_attributes").path("action").isTextual()
                    && COMMIT_SHA.matcher(payload.path("object_attributes").path("last_commit")
                    .path("id").asText()).matches();
            case "pipeline" -> !payload.path("object_attributes").path("id").isMissingNode()
                    && !payload.path("object_attributes").path("id").isNull()
                    && !payload.path("object_attributes").path("id").asText().isBlank()
                    && payload.path("object_attributes").path("status").isTextual()
                    && !payload.path("object_attributes").path("status").asText().isBlank()
                    && payload.path("object_attributes").path("ref").isTextual()
                    && COMMIT_SHA.matcher(payload.path("object_attributes").path("sha").asText()).matches();
            default -> false;
        };
    }

    private record EventSpec(String routingType, String objectKind) { }
}
