package com.releasetrace.feedback;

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
@Table(name = "email_delivery_attempts")
public class EmailDeliveryAttempt {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "feedback_request_id", nullable = false)
    private FeedbackRequest feedbackRequest;

    @Column(name = "recipient_email", nullable = false, length = 320)
    private String recipientEmail;

    @Column(nullable = false, length = 255)
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 16)
    private EmailDeliveryStatus deliveryStatus;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "error_summary", length = 240)
    private String errorSummary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected EmailDeliveryAttempt() { }

    public EmailDeliveryAttempt(FeedbackRequest feedbackRequest, String recipientEmail, String subject,
                                EmailDeliveryStatus deliveryStatus, int attemptNumber, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.feedbackRequest = feedbackRequest;
        this.recipientEmail = recipientEmail;
        this.subject = subject;
        this.deliveryStatus = deliveryStatus;
        this.attemptNumber = attemptNumber;
        this.createdAt = createdAt;
    }

    public void markSent(Instant sentAt) {
        this.deliveryStatus = EmailDeliveryStatus.SENT;
        this.errorSummary = null;
        this.sentAt = sentAt;
    }

    public void markFailed(String safeSummary) {
        this.deliveryStatus = EmailDeliveryStatus.FAILED;
        this.errorSummary = safeSummary;
        this.sentAt = null;
    }

    public void markRetrying() {
        this.deliveryStatus = EmailDeliveryStatus.RETRYING;
        this.errorSummary = null;
    }

    public UUID getId() { return id; }
    public FeedbackRequest getFeedbackRequest() { return feedbackRequest; }
    public String getRecipientEmail() { return recipientEmail; }
    public String getSubject() { return subject; }
    public EmailDeliveryStatus getDeliveryStatus() { return deliveryStatus; }
    public int getAttemptNumber() { return attemptNumber; }
    public String getErrorSummary() { return errorSummary; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
}
