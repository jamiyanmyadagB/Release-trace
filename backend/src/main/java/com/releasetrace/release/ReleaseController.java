package com.releasetrace.release;

import com.releasetrace.identity.AuthenticatedUser;
import com.releasetrace.release.ReleaseDtos.CreateReleaseRequest;
import com.releasetrace.release.ReleaseDtos.ReleaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/releases")
@Tag(name = "Releases", description = "Create and inspect tenant-owned release records")
@SecurityRequirement(name = "bearerAuth")
public class ReleaseController {
    private final ReleaseService releaseService;

    public ReleaseController(ReleaseService releaseService) {
        this.releaseService = releaseService;
    }

    @PostMapping
    @Operation(summary = "Ingest a release", description = "Idempotent for the same organization, provider, repository, commit SHA, and pipeline ID.")
    public ResponseEntity<ReleaseResponse> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreateReleaseRequest request) {
        ReleaseService.CreateResult result = releaseService.create(principal.getOrganizationId(), request);
        URI location = URI.create("/api/v1/releases/" + result.release().releaseId());
        if (result.created()) {
            return ResponseEntity.created(location).body(result.release());
        }
        return ResponseEntity.ok().location(location).body(result.release());
    }

    @GetMapping
    @Operation(summary = "List releases", description = "Returns the latest 100 releases in the authenticated organization.")
    public List<ReleaseResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
        return releaseService.list(principal.getOrganizationId());
    }

    @GetMapping("/{releaseId}")
    @Operation(summary = "Get a release", description = "Looks up a release only within the authenticated organization.")
    public ReleaseResponse get(@AuthenticationPrincipal AuthenticatedUser principal,
                               @PathVariable String releaseId) {
        return releaseService.get(principal.getOrganizationId(), releaseId);
    }
}
