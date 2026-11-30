package com.releasetrace.devtools;

import com.releasetrace.identity.AuthenticatedUser;
import com.releasetrace.integration.github.WebhookIngestionService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Local-only helper that queues a realistic GitHub payload through the real
 * webhook ingestion path, so the worker and receipts can be exercised without
 * a tunnel or a signed request.
 *
 * <p>Disabled unless {@code DEV_SAMPLE_EVENTS=true} is set on the API process.
 * The endpoint is still ADMIN-only, never accepts caller-supplied payloads, and
 * records the event under a {@code local-} delivery ID so it is distinguishable
 * from a real GitHub delivery.</p>
 */
@RestController
@RequestMapping("/api/v1/dev/sample-events")
@ConditionalOnProperty(name = "release-trace.dev.sample-events-enabled", havingValue = "true")
public class DevSampleEventController {
    private final WebhookIngestionService ingestionService;

    private final String webhookSecretConfiguredFlag;

    public DevSampleEventController(
            WebhookIngestionService ingestionService,
            @Value("${release-trace.webhook.github-secret:}") String githubSecret) {
        this.ingestionService = ingestionService;
        this.webhookSecretConfiguredFlag = githubSecret == null ? "" : githubSecret;
    }

    @PostMapping("/github")
    @PreAuthorize("hasRole('ADMIN')")
    public SampleEventResult github(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @RequestParam(defaultValue = "push") String kind) {
        if (!"push".equals(kind) && !"failed-pipeline".equals(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "kind must be push or failed-pipeline");
        }
        String deliveryId = "local-" + UUID.randomUUID();
        String eventType = "push".equals(kind) ? "push" : "workflow_run";
        byte[] payload = samplePayload(kind, principal.getOrganizationId()).getBytes(StandardCharsets.UTF_8);

        boolean accepted;
        try {
            accepted = ingestionService.accept("github", deliveryId, eventType, payload);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The sample event could not be queued. Is RabbitMQ running?", exception);
        }
        boolean duplicate = !accepted;
        return new SampleEventResult(deliveryId, eventType, accepted || duplicate, duplicate, Instant.now());
    }

    private String samplePayload(String kind, Object organizationId) {
        String repository = "northstar/sample-service";
        String sha = UUID.nameUUIDFromBytes(("sample:" + kind + ":" + organizationId)
                .getBytes(StandardCharsets.UTF_8)).toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        String branch = "main";
        String occurred = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        if ("push".equals(kind)) {
            return """
                    {
                      "ref": "refs/heads/%s",
                      "repository": { "full_name": "%s" },
                      "after": "%s",
                      "head_commit": { "id": "%s", "message": "Sample commit from Release-Trace dev tools" },
                      "sender": { "login": "release-trace-dev" },
                      "delivery_source": "dev-sample",
                      "occurred_at": "%s"
                    }
                    """.formatted(branch, repository, sha, sha, occurred);
        }
        return """
                {
                  "action": "completed",
                  "repository": { "full_name": "%s" },
                  "workflow_run": {
                    "id": %d,
                    "name": "sample-pipeline",
                    "head_branch": "%s",
                    "head_sha": "%s",
                    "status": "completed",
                    "conclusion": "failure",
                    "html_url": "https://example.invalid/%s/actions/runs/%d"
                  },
                  "sender": { "login": "release-trace-dev" },
                  "delivery_source": "dev-sample",
                  "occurred_at": "%s"
                }
                """.formatted(repository, Math.abs(sha.hashCode()), branch, sha, repository,
                Math.abs(sha.hashCode()), occurred);
    }

    public record SampleEventResult(String deliveryId, String eventType, boolean accepted,
                                    boolean duplicate, Instant publishedAt) { }
}
