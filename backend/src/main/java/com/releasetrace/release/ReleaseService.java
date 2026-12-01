package com.releasetrace.release;

import com.releasetrace.audit.AuditService;
import com.releasetrace.release.ReleaseDtos.CreateReleaseRequest;
import com.releasetrace.release.ReleaseDtos.ReleaseResponse;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReleaseService {
    private final ReleaseRepository releaseRepository;
    private final ReleaseIdGenerator releaseIdGenerator;
    private final AuditService auditService;

    public ReleaseService(ReleaseRepository releaseRepository, ReleaseIdGenerator releaseIdGenerator,
                          AuditService auditService) {
        this.releaseRepository = releaseRepository;
        this.releaseIdGenerator = releaseIdGenerator;
        this.auditService = auditService;
    }

    @Transactional
    public CreateResult create(UUID organizationId, CreateReleaseRequest request) {
        String provider = request.provider().trim().toLowerCase(Locale.ROOT);
        String repository = request.repository().trim();
        String commitSha = request.commitSha().trim().toLowerCase(Locale.ROOT);
        String pipelineId = request.pipelineId().trim();

        int inserted = releaseRepository.insertIfAbsent(UUID.randomUUID(), releaseIdGenerator.generate(),
                organizationId, provider, repository, commitSha, pipelineId, Instant.now());
        ReleaseRecord release = releaseRepository
                .findByOrganization_IdAndProviderAndRepositoryNameAndCommitShaAndPipelineId(
                        organizationId, provider, repository, commitSha, pipelineId)
                .orElseThrow(() -> new IllegalStateException("Release insert was not persisted"));
        if (inserted == 1) {
            auditService.record(organizationId, null, "RELEASE_CREATED", "RELEASE",
                    release.getReleaseId(), provider + " · " + repository);
        }
        return new CreateResult(ReleaseResponse.from(release), inserted == 1);
    }

    @Transactional(readOnly = true)
    public List<ReleaseResponse> list(UUID organizationId) {
        return releaseRepository.findTop100ByOrganization_IdOrderByCreatedAtDesc(organizationId)
                .stream().map(ReleaseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ReleaseResponse get(UUID organizationId, String releaseId) {
        return releaseRepository.findByOrganization_IdAndReleaseId(organizationId, releaseId)
                .map(ReleaseResponse::from)
                .orElseThrow(ReleaseNotFoundException::new);
    }

    public record CreateResult(ReleaseResponse release, boolean created) { }
}
