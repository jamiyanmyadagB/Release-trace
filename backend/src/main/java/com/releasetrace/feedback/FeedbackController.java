package com.releasetrace.feedback;

import com.releasetrace.feedback.FeedbackDtos.FeedbackSummary;
import com.releasetrace.feedback.FeedbackDtos.PublicFeedbackView;
import com.releasetrace.identity.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class FeedbackController {
    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/releases/{releaseId}/feedback-requests")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send feedback requests for a release to notification-enabled organization stakeholders")
    public FeedbackDtos.RequestBatchResult requestForRelease(
            @AuthenticationPrincipal AuthenticatedUser principal, @PathVariable String releaseId) {
        return feedbackService.requestForRelease(principal.getOrganizationId(), releaseId);
    }

    @GetMapping("/feedback/public/{token}")
    @Operation(summary = "Read the public details for a single-use feedback link")
    public PublicFeedbackView publicFeedback(@PathVariable String token) {
        return feedbackService.getPublicFeedback(token);
    }

    @PostMapping("/feedback/public/{token}/response")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit one response using a single-use feedback link")
    public FeedbackDtos.SubmissionReceipt submit(@PathVariable String token,
                                                   @Valid @RequestBody FeedbackDtos.SubmitFeedbackRequest request) {
        feedbackService.submitPublicFeedback(token, request);
        return new FeedbackDtos.SubmissionReceipt("ANSWERED");
    }

    @GetMapping("/feedback/summary")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get organization feedback metrics")
    public FeedbackSummary summary(@AuthenticationPrincipal AuthenticatedUser principal) {
        return feedbackService.summary(principal.getOrganizationId());
    }

    @GetMapping("/releases/{releaseId}/feedback")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get feedback for one release in the authenticated organization")
    public FeedbackSummary summaryForRelease(@AuthenticationPrincipal AuthenticatedUser principal,
                                             @PathVariable String releaseId) {
        return feedbackService.summaryForRelease(principal.getOrganizationId(), releaseId);
    }
}
