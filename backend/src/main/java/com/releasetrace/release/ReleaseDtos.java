package com.releasetrace.release;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ReleaseDtos {
    private ReleaseDtos() { }

    public record CreateReleaseRequest(
            @NotBlank
            @Pattern(regexp = "(?i)^[a-z0-9][a-z0-9._-]{0,63}$")
            @Schema(description = "CI/CD provider identifier", example = "github-actions")
            String provider,
            @NotBlank @Size(max = 255)
            @Schema(description = "Repository identifier supplied by the provider", example = "northstar/api")
            String repository,
            @NotBlank
            @Pattern(regexp = "(?i)^(?:[0-9a-f]{40}|[0-9a-f]{64})$")
            @Schema(description = "Full SHA-1 or SHA-256 commit hash", example = "0123456789abcdef0123456789abcdef01234567")
            String commitSha,
            @NotBlank @Size(max = 128)
            @Schema(description = "Stable pipeline or workflow run identifier", example = "run-4812")
            String pipelineId) { }

    public record ReleaseResponse(
            UUID id,
            String releaseId,
            UUID organizationId,
            String provider,
            String repository,
            String commitSha,
            String pipelineId,
            Instant createdAt) {
        public static ReleaseResponse from(ReleaseRecord release) {
            return new ReleaseResponse(release.getId(), release.getReleaseId(),
                    release.getOrganization().getId(), release.getProvider(), release.getRepositoryName(),
                    release.getCommitSha(), release.getPipelineId(), release.getCreatedAt());
        }
    }
}
