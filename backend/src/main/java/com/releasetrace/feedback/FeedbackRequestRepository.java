package com.releasetrace.feedback;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedbackRequestRepository extends JpaRepository<FeedbackRequest, UUID> {
    Optional<FeedbackRequest> findByTokenHash(String tokenHash);

    Optional<FeedbackRequest> findFirstByReleaseRecord_IdAndStakeholderUser_IdAndStatusInAndExpiresAtAfterOrderByCreatedAtDesc(
            UUID releaseRecordId, UUID stakeholderUserId, Collection<FeedbackRequestStatus> statuses, Instant now);

    boolean existsByReleaseRecord_IdAndStakeholderUser_IdAndStatus(
            UUID releaseRecordId, UUID stakeholderUserId, FeedbackRequestStatus status);

    List<FeedbackRequest> findAllByOrganization_IdAndReleaseRecord_IdOrderByCreatedAtDesc(
            UUID organizationId, UUID releaseRecordId);

    List<FeedbackRequest> findAllByOrganization_IdAndStatusOrderByAnsweredAtDesc(
            UUID organizationId, FeedbackRequestStatus status);
}
