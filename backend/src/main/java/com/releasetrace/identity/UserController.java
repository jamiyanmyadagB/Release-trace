package com.releasetrace.identity;

import com.releasetrace.identity.AuthDtos.UserSummary;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserSummary> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return userService.list(principal.getOrganizationId());
    }

    @GetMapping("/{userId}")
    public UserSummary get(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable UUID userId) {
        return userService.get(principal.getOrganizationId(), userId);
    }

    @PatchMapping("/{userId}/notifications")
    @PreAuthorize("hasRole('ADMIN')")
    public UserSummary updateNotifications(@AuthenticationPrincipal AuthenticatedUser principal,
                                           @PathVariable UUID userId,
                                           @Valid @RequestBody NotificationPreferenceRequest request) {
        return userService.updateNotifications(principal.getOrganizationId(), userId, request.enabled());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserSummary create(@AuthenticationPrincipal AuthenticatedUser principal,
                              @Valid @RequestBody CreateUserRequest request) {
        return userService.create(principal.getOrganizationId(), request);
    }

    public record NotificationPreferenceRequest(
            @jakarta.validation.constraints.NotNull Boolean enabled) { }
}
