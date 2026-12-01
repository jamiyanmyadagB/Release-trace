package com.releasetrace.integration.github;

import java.io.IOException;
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
@RequestMapping("/api/v1/webhooks/github")
public class GitHubWebhookController {
    private static final Pattern DELIVERY_ID = Pattern.compile("[A-Za-z0-9-]{1,128}");
    private static final Pattern EVENT_TYPE = Pattern.compile("[A-Za-z0-9_.-]{1,64}");

    private final GitHubSignatureVerifier signatureVerifier;
    private final WebhookIngestionService ingestionService;
    private final WebhookReleaseAutomation releaseAutomation;

    public GitHubWebhookController(GitHubSignatureVerifier signatureVerifier,
                                   WebhookIngestionService ingestionService,
                                   WebhookReleaseAutomation releaseAutomation) {
        this.signatureVerifier = signatureVerifier;
        this.ingestionService = ingestionService;
        this.releaseAutomation = releaseAutomation;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> receive(
            @RequestHeader("X-Hub-Signature-256") String signature,
            @RequestHeader("X-GitHub-Delivery") String deliveryId,
            @RequestHeader("X-GitHub-Event") String eventType,
            @RequestBody byte[] rawPayload) {
        if (rawPayload.length == 0 || !DELIVERY_ID.matcher(deliveryId).matches()
                || !EVENT_TYPE.matcher(eventType).matches()) {
            return ResponseEntity.badRequest().build();
        }
        if (!signatureVerifier.isValid(rawPayload, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        boolean accepted = ingestionService.accept(deliveryId, eventType, rawPayload);
        if (accepted) {
            try {
                releaseAutomation.handle(eventType, rawPayload);
            } catch (IOException exception) {
                return ResponseEntity.badRequest().build();
            }
        }
        return ResponseEntity.accepted().build();
    }

    @ExceptionHandler(WebhookPublishException.class)
    public ResponseEntity<Void> publishFailed() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
}
