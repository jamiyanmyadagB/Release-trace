package com.releasetrace.feedback;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class FeedbackDtos {
    private FeedbackDtos() { }

    public record PublicFeedbackView(String releaseId, String summary, Instant expiresAt,
                                     String stakeholderType, String state) { }

    public record SubmitFeedbackRequest(
            @Min(1) @Max(5) int rating,
            @NotNull FeedbackCategory category,
            @Size(max = 1000) String comment) { }

    public record SubmissionReceipt(String status) { }

    public record RequestBatchResult(String releaseId, int eligibleRecipients, int requested,
                                     int alreadyActive, int emailSent, int emailFailed) { }

    public record EmailPreview(String releaseId, String stakeholderType, String recipientHint,
                               String subject, String body, boolean notificationsEnabled) { }

    public record FeedbackSummary(BigDecimal averageRating, long responseCount,
                                  List<ReleaseRating> perRelease,
                                  List<CategoryCount> mostReportedCategories,
                                  List<RecentComment> latestComments) { }

    public record ReleaseRating(String releaseId, BigDecimal averageRating, long responseCount) { }

    public record CategoryCount(FeedbackCategory category, long count) { }

    public record RecentComment(String releaseId, String stakeholderType, int rating,
                                FeedbackCategory category, String comment, Instant answeredAt) { }
}
