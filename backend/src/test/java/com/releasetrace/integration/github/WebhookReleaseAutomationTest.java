package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WebhookReleaseAutomationTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void pushResolvesOwningTenantAndNotifiesOnlyOptedInStakeholders() throws Exception {
        Organization organization = new Organization("demo");
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        when(organizations.findByNameIgnoreCase("demo")).thenReturn(Optional.of(organization));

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

        String payload = "{\"repository\":{\"full_name\":\"demo/repo\",\"owner\":{\"login\":\"demo\"}},"
                + "\"head_commit\":{\"id\":\"" + "a".repeat(40) + "\"}}";
        assertTrue(automation.handle("push", payload.getBytes()));
        verify(releases).create(eq(organization.getId()), any(CreateReleaseRequest.class));
        verify(emails).sendDigest("demo@example.test", "RLX-TEST0000001", "demo/repo", "github");
        verify(emails, never()).sendDigest("muted@example.test", "RLX-TEST0000001", "demo/repo", "github");
    }

    @Test
    void unknownOwnerIsRejectedSoNoCrossTenantReleaseIsCreated() throws Exception {
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        when(organizations.findByNameIgnoreCase("stranger")).thenReturn(Optional.empty());
        AppUserRepository users = mock(AppUserRepository.class);
        ReleaseService releases = mock(ReleaseService.class);
        EmailTemplateService emails = mock(EmailTemplateService.class);

        WebhookReleaseAutomation automation =
                new WebhookReleaseAutomation(mapper, releases, organizations, users, emails);

        String payload = "{\"repository\":{\"full_name\":\"stranger/repo\"},"
                + "\"head_commit\":{\"id\":\"" + "b".repeat(40) + "\"}}";
        assertFalse(automation.handle("push", payload.getBytes()));
        verifyNoInteractions(releases, users, emails);
    }

    @Test
    void nonPushEventsAreIgnored() throws Exception {
        OrganizationRepository organizations = mock(OrganizationRepository.class);
        ReleaseService releases = mock(ReleaseService.class);
        WebhookReleaseAutomation automation = new WebhookReleaseAutomation(mapper,
                releases, organizations, mock(AppUserRepository.class), mock(EmailTemplateService.class));
        assertFalse(automation.handle("pull_request", "{}".getBytes()));
        verifyNoInteractions(releases, organizations);
    }
}