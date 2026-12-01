package com.releasetrace.feedback;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class FeedbackDtos {
    private FeedbackDtos() { }

    public record CreateFeedbackRequest(@NotNull UUID releaseRecordId, @NotNull UUID stakeholderUserId) { }

    public record FeedbackLinkResponse(String token, String link, Instant expiresAt) { }

    public record PublicFeedbackResponse(String releaseId, String summary, Instant expiresAt, String state) { }

    public record SubmitFeedbackRequest(
            @Min(1) @Max(5) int rating,
            @NotBlank @Size(max = 32) String category,
            @Size(max = 1000) String comment) { }

    public record FeedbackSummaryResponse(
            double averageRating,
            long responseCount,
            List<ReleaseRating> perRelease,
            List<CategoryCount> mostReportedCategories,
            List<CommentEntry> latestComments) { }

    public record ReleaseRating(String releaseId, double averageRating, long responseCount) { }

    public record CategoryCount(String category, long count) { }

    public record CommentEntry(String releaseId, String stakeholderType, int rating,
                               String category, String comment, Instant answeredAt) { }
}