package com.releasetrace.feedback;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailDeliveryAttemptRepository extends JpaRepository<EmailDeliveryAttempt, UUID> {
    Optional<EmailDeliveryAttempt> findFirstByFeedbackRequest_IdOrderByAttemptNumberDesc(UUID feedbackRequestId);
}
