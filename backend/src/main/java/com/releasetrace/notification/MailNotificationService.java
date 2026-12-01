package com.releasetrace.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Minimal SMTP notification sender.
 *
 * <p>Reads the standard {@code spring.mail.*} connection settings (mapped to
 * {@code SMTP_*} environment variables in application.yml) plus the sender
 * address from {@code spring.mail.from} / {@code MAIL_FROM}.
 *
 * <p>When no SMTP host is configured, sends are skipped and reported as
 * {@link MailDeliveryResult#SKIPPED_NOT_CONFIGURED} instead of throwing, so
 * local development and tests never depend on live credentials.
 */
@Service
public class MailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(MailNotificationService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String host;

    public MailNotificationService(
            JavaMailSender mailSender,
            @Value("${spring.mail.from:release-trace@example.test}") String fromAddress,
            @Value("${spring.mail.host:}") String host) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.host = host;
    }

    /** True when an SMTP host is configured; otherwise notifications are skipped. */
    public boolean isConfigured() {
        return host != null && !host.isBlank();
    }

    /** Sender address used for outgoing notifications. */
    public String getFromAddress() {
        return fromAddress;
    }

    public MailDeliveryResult sendNotification(String recipient, String subject, String body) {
        if (recipient == null || recipient.isBlank()) {
            throw new IllegalArgumentException("recipient must not be blank");
        }
        if (!isConfigured()) {
            log.warn("Skipped notification to '{}' (subject '{}'): spring.mail.host is not configured",
                    recipient, subject);
            return MailDeliveryResult.SKIPPED_NOT_CONFIGURED;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (org.springframework.mail.MailException exception) {
            log.warn("Mail delivery failed to '{}' (subject '{}'): {}", recipient, subject, exception.getMessage());
            return MailDeliveryResult.FAILED;
        }
        log.info("Sent notification to '{}' (subject '{}')", recipient, subject);
        return MailDeliveryResult.SENT;
    }

    public enum MailDeliveryResult {
        SENT,
        SKIPPED_NOT_CONFIGURED,
        FAILED
    }
}
