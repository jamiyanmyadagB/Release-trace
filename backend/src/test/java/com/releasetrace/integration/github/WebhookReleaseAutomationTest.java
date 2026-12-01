package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.releasetrace.identity.AppUser;
import com.releasetrace.identity.AppUserRepository;
import com.releasetrace.identity.Organization;
import com.releasetrace.identity.OrganizationRepository;
import com.releasetrace.identity.Role;
import com.releasetrace.identity.StakeholderType;
import com.releasetrace.notification.EmailTemplateService;
import com.releasetrace.release.ReleaseDtos.CreateReleaseRequest;
import com.releasetrace.release.ReleaseDtos.ReleaseResponse;
import com.releasetrace.release.ReleaseService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WebhookReleaseAutomationTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void pushCreatesReleaseAndNotifiesOptedInStakeholders() throws Exception {
        Organization organization = new Organization("Demo Org");
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        when(organizations.findAll()).thenReturn(List.of(organization));

        AppUser notified = new AppUser(organization, "Demo Admin", "demo@example.test", "hash",
                Role.ADMIN, StakeholderType.DEVELOPER, true);
        AppUser muted = new AppUser(organization, "Muted User", "muted@example.test", "hash",
                Role.VIEWER, StakeholderType.TESTER, false);
        AppUserRepository users = mock(AppUserRepository.class);
        when(users.findAllByOrganization_IdOrderByCreatedAtAsc(organization.getId()))
                .thenReturn(List.of(notified, muted));

        ReleaseService releases = mock(ReleaseService.class);
        ReleaseResponse response = new ReleaseResponse(UUID.randomUUID(), "RLX-TEST0000001",
                organization.getId(), "github", "demo/repo", "a".repeat(40), "push-aaaaaaaaaaaa", Instant.now());
        when(releases.create(eq(organization.getId()), any(CreateReleaseRequest.class)))
                .thenReturn(new ReleaseService.CreateResult(response, true));

        EmailTemplateService emails = mock(EmailTemplateService.class);

        WebhookReleaseAutomation automation =
                new WebhookReleaseAutomation(mapper, releases, organizations, users, emails);

        String payload = "{\"repository\":{\"full_name\":\"demo/repo\"},\"head_commit\":{\"id\":\"" + "a".repeat(40) + "\"}}";
        assertTrue(automation.handle("push", payload.getBytes()));
        verify(emails).sendDigest("demo@example.test", "RLX-TEST0000001", "demo/repo", "github");
        verify(emails, never()).sendDigest("muted@example.test", "RLX-TEST0000001", "demo/repo", "github");
    }

    @Test
    void nonPushEventsAreIgnored() throws Exception {
        WebhookReleaseAutomation automation = new WebhookReleaseAutomation(mapper,
                mock(ReleaseService.class), mock(OrganizationRepository.class),
                mock(AppUserRepository.class), mock(EmailTemplateService.class));
        assertFalse(automation.handle("pull_request", "{}".getBytes()));
    }
}