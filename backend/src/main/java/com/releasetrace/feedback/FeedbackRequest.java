package com.releasetrace.feedback;

import com.releasetrace.identity.AppUser;
import com.releasetrace.identity.Organization;
import com.releasetrace.release.ReleaseRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "feedback_requests")
public class FeedbackRequest {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "release_record_id", nullable = false)
    private ReleaseRecord releaseRecord;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stakeholder_user_id", nullable = false)
    private AppUser stakeholderUser;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FeedbackRequestStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "answered_at")
    private Instant answeredAt;

    @Column(name = "rating")
    private Integer rating;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 32)
    private FeedbackCategory category;

    @Column(name = "comment", length = 1000)
    private String comment;

    protected FeedbackRequest() { }

    public FeedbackRequest(ReleaseRecord releaseRecord, Organization organization, AppUser stakeholderUser,
                           String tokenHash, Instant createdAt, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.releaseRecord = releaseRecord;
        this.organization = organization;
        this.stakeholderUser = stakeholderUser;
        this.tokenHash = tokenHash;
        this.status = FeedbackRequestStatus.PENDING;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public void markSent() {
        if (status == FeedbackRequestStatus.PENDING) {
            status = FeedbackRequestStatus.SENT;
        }
    }

    public void markExpired() {
        if (status == FeedbackRequestStatus.PENDING || status == FeedbackRequestStatus.SENT) {
            status = FeedbackRequestStatus.EXPIRED;
        }
    }

    public void answer(int rating, FeedbackCategory category, String comment, Instant answeredAt) {
        if (status != FeedbackRequestStatus.PENDING && status != FeedbackRequestStatus.SENT) {
            throw new IllegalStateException("Feedback request is not answerable");
        }
        this.rating = rating;
        this.category = category;
        this.comment = comment;
        this.answeredAt = answeredAt;
        this.status = FeedbackRequestStatus.ANSWERED;
    }

    public UUID getId() { return id; }
    public ReleaseRecord getReleaseRecord() { return releaseRecord; }
    public Organization getOrganization() { return organization; }
    public AppUser getStakeholderUser() { return stakeholderUser; }
    public String getTokenHash() { return tokenHash; }
    public FeedbackRequestStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAnsweredAt() { return answeredAt; }
    public Integer getRating() { return rating; }
    public FeedbackCategory getCategory() { return category; }
    public String getComment() { return comment; }
}
