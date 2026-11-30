package com.releasetrace.settings;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings/integrations")
public class IntegrationStatusController {
    private final boolean githubWebhookConfigured;
    private final boolean gitlabWebhookConfigured;
    private final boolean smtpHostConfigured;
    private final boolean smtpCredentialsConfigured;

    public IntegrationStatusController(
            @Value("${release-trace.webhook.github-secret:}") String githubSecret,
            @Value("${release-trace.webhook.gitlab-token:}") String gitlabToken,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${spring.mail.password:}") String smtpPassword) {
        this.githubWebhookConfigured = configured(githubSecret);
        this.gitlabWebhookConfigured = configured(gitlabToken);
        this.smtpHostConfigured = configured(smtpHost);
        this.smtpCredentialsConfigured = configured(smtpHost)
                && configured(smtpUsername) && configured(smtpPassword);
    }

    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN')")
    public IntegrationStatus status() {
        return new IntegrationStatus(githubWebhookConfigured, gitlabWebhookConfigured,
                smtpHostConfigured, smtpCredentialsConfigured);
    }

    private static boolean configured(String value) {
        return value != null && !value.isBlank();
    }

    public record IntegrationStatus(boolean githubWebhookConfigured,
                                    boolean gitlabWebhookConfigured,
                                    boolean smtpHostConfigured,
                                    boolean smtpCredentialsConfigured) { }
}
