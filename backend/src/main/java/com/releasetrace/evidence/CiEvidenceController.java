package com.releasetrace.evidence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.releasetrace.identity.AuthenticatedUser;
import com.releasetrace.release.ReleaseDtos.ReleaseResponse;
import com.releasetrace.release.ReleaseService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/releases/{releaseId}/evidence")
public class CiEvidenceController {
    private static final String COMMIT_SHA = "(?i)^(?:[0-9a-f]{40}|[0-9a-f]{64})$";
    private static final String PIPELINE_STATUS = "(?i)^(created|waiting_for_resource|preparing|pending|running|success|failed|canceled|cancelled|skipped|manual|scheduled)$";

    private final ReleaseService releaseService;
    private final EvidenceService evidenceService;
    private final ObjectMapper objectMapper;
    private final JUnitReportParser junitReportParser;

    public CiEvidenceController(ReleaseService releaseService, EvidenceService evidenceService,
                                ObjectMapper objectMapper) {
        this.releaseService = releaseService;
        this.evidenceService = evidenceService;
        this.objectMapper = objectMapper;
        this.junitReportParser = new JUnitReportParser();
    }

    @org.springframework.web.bind.annotation.GetMapping
    public java.util.List<EvidenceRecord> listEvidence(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String releaseId) {
        ReleaseResponse release = scopedRelease(principal, releaseId);
        return evidenceService.listForRelease(release.id());
    }

    @PostMapping("/pipeline")
    public ResponseEntity<EvidenceRecord> ingestPipeline(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String releaseId,
            @Valid @RequestBody PipelineEvidenceRequest request) {
        ReleaseResponse release = scopedRelease(principal, releaseId);
        verifyReleaseMatch(release, request.provider(), request.pipelineId(), request.commitSha());
        String payload = json(request);
        EvidenceRecord evidence = evidenceService.append(release.id(), EvidenceType.PIPELINE, payload,
                release.provider(), request.pipelineId());
        return ResponseEntity.ok(evidence);
    }

    @PostMapping("/junit")
    public ResponseEntity<EvidenceRecord> ingestJUnit(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String releaseId,
            @Valid @RequestBody JUnitEvidenceRequest request) {
        ReleaseResponse release = scopedRelease(principal, releaseId);
        verifyReleaseMatch(release, request.provider(), request.pipelineId(), request.commitSha());
        JUnitReportParser.JUnitSummary summary;
        try {
            summary = junitReportParser.parse(request.reportXml());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "JUnit report is invalid", exception);
        }
        String payload = json(summary);
        EvidenceRecord evidence = evidenceService.append(release.id(), EvidenceType.TEST_RESULT, payload,
                release.provider(), request.pipelineId() + ":junit");
        return ResponseEntity.ok(evidence);
    }

    @PostMapping("/artifacts")
    public ResponseEntity<EvidenceRecord> ingestArtifactManifest(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String releaseId,
            @Valid @RequestBody ArtifactEvidenceRequest request) {
        ReleaseResponse release = scopedRelease(principal, releaseId);
        verifyReleaseMatch(release, request.provider(), request.pipelineId(), request.commitSha());
        String sourceIdentifier = request.pipelineId() + ":artifact:" + request.artifactName();
        ArtifactManifest manifest = new ArtifactManifest(request.artifactName(), request.mediaType(),
                request.sizeBytes(), request.sha256().toLowerCase(Locale.ROOT));
        EvidenceRecord evidence = evidenceService.append(release.id(), EvidenceType.BUILD, json(manifest),
                release.provider(), sourceIdentifier);
        return ResponseEntity.ok(evidence);
    }

    private ReleaseResponse scopedRelease(AuthenticatedUser principal, String releaseId) {
        return releaseService.get(principal.getOrganizationId(), releaseId);
    }

    private void verifyReleaseMatch(ReleaseResponse release, String provider, String pipelineId, String commitSha) {
        if (!release.provider().equalsIgnoreCase(provider)
                || !release.pipelineId().equals(pipelineId)
                || !release.commitSha().equalsIgnoreCase(commitSha)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "CI evidence provider, pipeline ID, and commit must match the target release");
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("CI evidence could not be serialized", exception);
        }
    }

    public record PipelineEvidenceRequest(
            @NotBlank @Size(max = 64) @Pattern(regexp = "(?i)^[a-z0-9][a-z0-9._-]{0,63}$") String provider,
            @NotBlank @Size(max = 128) String pipelineId,
            @NotBlank @Pattern(regexp = COMMIT_SHA) String commitSha,
            @NotBlank @Pattern(regexp = PIPELINE_STATUS) String status,
            @NotBlank @Size(max = 255) String ref,
            @Size(max = 2048) String url) { }

    public record JUnitEvidenceRequest(
            @NotBlank @Size(max = 64) @Pattern(regexp = "(?i)^[a-z0-9][a-z0-9._-]{0,63}$") String provider,
            @NotBlank @Size(max = 128) String pipelineId,
            @NotBlank @Pattern(regexp = COMMIT_SHA) String commitSha,
            @NotBlank @Size(max = 5 * 1024 * 1024) String reportXml) { }

    public record ArtifactEvidenceRequest(
            @NotBlank @Size(max = 64) @Pattern(regexp = "(?i)^[a-z0-9][a-z0-9._-]{0,63}$") String provider,
            @NotBlank @Size(max = 128) String pipelineId,
            @NotBlank @Pattern(regexp = COMMIT_SHA) String commitSha,
            @NotBlank @Size(max = 100) String artifactName,
            @NotBlank @Size(max = 255) String mediaType,
            @NotNull @PositiveOrZero Long sizeBytes,
            @NotBlank @Pattern(regexp = "(?i)^[0-9a-f]{64}$") String sha256) { }

    public record ArtifactManifest(String artifactName, String mediaType, long sizeBytes, String sha256) { }
}
