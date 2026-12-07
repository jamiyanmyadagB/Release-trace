package com.releasetrace.identity;

import com.releasetrace.audit.AuditService;
import com.releasetrace.identity.AuthDtos.UserSummary;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final AppUserRepository users;
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(AppUserRepository users, OrganizationRepository organizations, PasswordEncoder passwordEncoder,
                       AuditService auditService) {
        this.users = users;
        this.organizations = organizations;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserSummary> list(UUID organizationId) {
        return users.findAllByOrganization_IdOrderByCreatedAtAsc(organizationId)
                .stream().map(UserSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public UserSummary get(UUID organizationId, UUID userId) {
        return users.findByIdAndOrganization_Id(userId, organizationId)
                .map(UserSummary::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    @Transactional
    public UserSummary setNotificationsEnabled(UUID organizationId, UUID userId, boolean enabled) {
        AppUser user = users.findByIdAndOrganization_Id(userId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setNotificationsEnabled(enabled);
        auditService.record(organizationId, userId, enabled ? "ROUTING_ENABLED" : "ROUTING_MUTED",
                "USER", userId.toString(), user.getEmail());
        return UserSummary.from(user);
    }

    @Transactional
    public UserSummary create(UUID organizationId, CreateUserRequest request) {
        // Allow shared email addresses for demo/stakeholder workspaces (e.g. all
        // stakeholders receiving notifications at a single inbox).
        Organization organization = organizations.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        AppUser user = users.save(new AppUser(organization, request.fullName(), request.email(),
                passwordEncoder.encode(request.password()), request.role(), request.stakeholderType(),
                request.notificationsEnabled()));
        return UserSummary.from(user);
    }
}
