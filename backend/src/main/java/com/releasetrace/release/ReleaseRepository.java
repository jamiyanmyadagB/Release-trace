package com.releasetrace.release;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReleaseRepository extends JpaRepository<ReleaseRecord, UUID> {
    Optional<ReleaseRecord> findByOrganization_IdAndReleaseId(UUID organizationId, String releaseId);

    Optional<ReleaseRecord> findByOrganization_IdAndProviderAndRepositoryNameAndCommitShaAndPipelineId(
            UUID organizationId, String provider, String repositoryName, String commitSha, String pipelineId);

    List<ReleaseRecord> findTop100ByOrganization_IdOrderByCreatedAtDesc(UUID organizationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO release_records
                (id, release_id, organization_id, provider, repository_name, commit_sha, pipeline_id, created_at)
            VALUES
                (:id, :releaseId, :organizationId, :provider, :repositoryName, :commitSha, :pipelineId, :createdAt)
            ON CONFLICT ON CONSTRAINT release_records_idempotency_key DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id,
                       @Param("releaseId") String releaseId,
                       @Param("organizationId") UUID organizationId,
                       @Param("provider") String provider,
                       @Param("repositoryName") String repositoryName,
                       @Param("commitSha") String commitSha,
                       @Param("pipelineId") String pipelineId,
                       @Param("createdAt") Instant createdAt);
}
