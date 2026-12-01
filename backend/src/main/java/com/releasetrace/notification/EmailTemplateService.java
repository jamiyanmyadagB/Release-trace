package com.releasetrace.notification;

import com.releasetrace.notification.MailNotificationService.MailDeliveryResult;
import org.springframework.stereotype.Service;

/**
 * Builds and sends distinct email formats for different stakeholder audiences:
 * digest (summary), technical (release details), and alert (action required).
 */
@Service
public class EmailTemplateService {

    private final MailNotificationService mail;

    public EmailTemplateService(MailNotificationService mail) {
        this.mail = mail;
    }

    public MailDeliveryResult sendDigest(String recipient, String releaseId, String repository, String provider) {
        String subject = "Release digest: " + releaseId;
        String body = "Release digest\n\n"
                + "Release: " + releaseId + "\n"
                + "Repository: " + repository + "\n"
                + "Provider: " + provider + "\n\n"
                + "This is a summary notification for stakeholders.\n";
        return mail.sendNotification(recipient, subject, body);
    }

    public MailDeliveryResult sendTechnical(String recipient, String releaseId, String commitSha, String pipelineId) {
        String subject = "Release technical details: " + releaseId;
        String body = "Release technical details\n\n"
                + "Release: " + releaseId + "\n"
                + "Commit SHA: " + commitSha + "\n"
                + "Pipeline: " + pipelineId + "\n\n"
                + "Evidence and pipeline status are available in the Release-Trace workspace.\n";
        return mail.sendNotification(recipient, subject, body);
    }

    public MailDeliveryResult sendAlert(String recipient, String releaseId, String reason) {
        String subject = "Action required: " + releaseId;
        String body = "Release alert\n\n"
                + "Release: " + releaseId + "\n"
                + "Reason: " + reason + "\n\n"
                + "Please review and take action in the Release-Trace workspace.\n";
        return mail.sendNotification(recipient, subject, body);
    }
}