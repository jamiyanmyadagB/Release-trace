package com.releasetrace.release;

import com.releasetrace.identity.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "release_records", uniqueConstraints = {
        @UniqueConstraint(name = "release_records_release_id_key", columnNames = "release_id"),
        @UniqueConstraint(name = "release_records_idempotency_key", columnNames = {
                "organization_id", "provider", "repository_name", "commit_sha", "pipeline_id"})
})
public class ReleaseRecord {
    @Id
    private UUID id;

    @Column(name = "release_id", nullable = false, length = 16)
    private String releaseId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(nullable = false, length = 64)
    private String provider;

    @Column(name = "repository_name", nullable = false, length = 255)
    private String repositoryName;

    @Column(name = "commit_sha", nullable = false, length = 64)
    private String commitSha;

    @Column(name = "pipeline_id", nullable = false, length = 128)
    private String pipelineId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReleaseRecord() { }

    public UUID getId() { return id; }
    public String getReleaseId() { return releaseId; }
    public Organization getOrganization() { return organization; }
    public String getProvider() { return provider; }
    public String getRepositoryName() { return repositoryName; }
    public String getCommitSha() { return commitSha; }
    public String getPipelineId() { return pipelineId; }
    public Instant getCreatedAt() { return createdAt; }
}
