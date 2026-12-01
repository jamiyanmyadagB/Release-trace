package com.releasetrace.integration.github;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.releasetrace.identity.AppUser;
import com.releasetrace.identity.AppUserRepository;
import com.releasetrace.identity.Organization;
import com.releasetrace.identity.OrganizationRepository;
import com.releasetrace.notification.EmailTemplateService;
import com.releasetrace.release.ReleaseDtos.CreateReleaseRequest;
import com.releasetrace.release.ReleaseService;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns a verified GitHub push delivery into a release record and notifies
 * opted-in stakeholders.
 *
 * <p>The webhook payload carries no tenant identity, so the owning organization
 * is resolved from the repository owner (GitHub {@code owner.login}, or the
 * prefix of {@code full_name}) matched case-insensitively against organization
 * names. A delivery whose owner does not resolve to exactly one organization is
 * ignored, so a webhook can never create a release in another tenant.
 */
@Service
public class WebhookReleaseAutomation {

    private static final Logger log = LoggerFactory.getLogger(WebhookReleaseAutomation.class);

    private final ObjectMapper objectMapper;
    private final ReleaseService releaseService;
    private final OrganizationRepository organizationRepository;
    private final AppUserRepository userRepository;
    private final EmailTemplateService emailTemplates;

    public WebhookReleaseAutomation(ObjectMapper objectMapper, ReleaseService releaseService,
                                    OrganizationRepository organizationRepository,
                                    AppUserRepository userRepository,
                                    EmailTemplateService emailTemplates) {
        this.objectMapper = objectMapper;
        this.releaseService = releaseService;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.emailTemplates = emailTemplates;
    }

    public boolean handle(String eventType, byte[] payload) throws IOException {
        if (!"push".equalsIgnoreCase(eventType)) {
            return false;
        }
        JsonNode root = objectMapper.readTree(payload);
        String repository = text(root.path("repository").path("full_name"));
        String commitSha = text(root.path("head_commit").path("id"));
        if (commitSha == null) {
            commitSha = text(root.path("after"));
        }
        if (repository == null || commitSha == null || !commitSha.matches("(?i)^[0-9a-f]{40}$")) {
            log.warn("Push delivery skipped: repository or commit SHA is missing/invalid");
            return false;
        }
        String owner = text(root.path("repository").path("owner").path("login"));
        if (owner == null) {
            owner = repository.contains("/") ? repository.substring(0, repository.indexOf('/')) : repository;
        }
        Organization organization = organizationRepository.findByNameIgnoreCase(owner).orElse(null);
        if (organization == null) {
            log.warn("Push delivery skipped: repository owner '{}' does not match any organization", owner);
            return false;
        }
        ReleaseService.CreateResult result = releaseService.create(organization.getId(),
                new CreateReleaseRequest("github", repository, commitSha, "push-" + commitSha.substring(0, 12)));
        if (!result.created()) {
            return false;
        }
        String releaseId = result.release().releaseId();
        List<AppUser> recipients = userRepository.findAllByOrganization_IdOrderByCreatedAtAsc(organization.getId());
        for (AppUser user : recipients) {
            if (user.isNotificationsEnabled()) {
                emailTemplates.sendDigest(user.getEmail(), releaseId, repository, "github");
            }
        }
        log.info("Created release {} from GitHub push for {}", releaseId, repository);
        return true;
    }

    private String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        String value = node.asText(null);
        return value == null || value.isBlank() ? null : value;
    }
}