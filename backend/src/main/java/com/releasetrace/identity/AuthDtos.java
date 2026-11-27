package com.releasetrace.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() { }

    public record RegisterRequest(
            @NotBlank @Size(max = 160) String organizationName,
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 128) String password,
            @NotNull StakeholderType stakeholderType) { }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserSummary user) { }

    public record UserSummary(UUID id, UUID organizationId, String fullName, String email,
                              Role role, StakeholderType stakeholderType,
                              boolean notificationsEnabled, Instant createdAt) {
        public static UserSummary from(AppUser user) {
            return from(user, user.getOrganizationId());
        }

        public static UserSummary from(AppUser user, UUID organizationId) {
            return new UserSummary(user.getId(), organizationId, user.getFullName(),
                    user.getEmail(), user.getRole(), user.getStakeholderType(),
                    user.isNotificationsEnabled(), user.getCreatedAt());
        }
    }
}
