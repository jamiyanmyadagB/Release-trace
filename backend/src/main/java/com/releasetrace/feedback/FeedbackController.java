package com.releasetrace.feedback;

import com.releasetrace.feedback.FeedbackDtos.CreateFeedbackRequest;
import com.releasetrace.feedback.FeedbackDtos.FeedbackLinkResponse;
import com.releasetrace.feedback.FeedbackDtos.FeedbackSummaryResponse;
import com.releasetrace.feedback.FeedbackDtos.PublicFeedbackResponse;
import com.releasetrace.feedback.FeedbackDtos.SubmitFeedbackRequest;
import com.releasetrace.identity.AuthenticatedUser;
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
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping("/requests")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackLinkResponse create(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @Valid @RequestBody CreateFeedbackRequest request) {
        return feedbackService.createRequest(principal.getOrganizationId(),
                request.releaseRecordId(), request.stakeholderUserId());
    }

    @GetMapping("/summary")
    @PreAuthorize("hasRole('ADMIN')")
    public FeedbackSummaryResponse summary(@AuthenticationPrincipal AuthenticatedUser principal) {
        return feedbackService.summary(principal.getOrganizationId());
    }

    @GetMapping("/public/{token}")
    public PublicFeedbackResponse publicView(@PathVariable String token) {
        return feedbackService.getPublic(token);
    }

    @PostMapping("/public/{token}/response")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@PathVariable String token, @Valid @RequestBody SubmitFeedbackRequest request) {
        feedbackService.answer(token, request.rating(), request.category(), request.comment());
    }
}