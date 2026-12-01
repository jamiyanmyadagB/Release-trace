package com.releasetrace.notification;

import com.releasetrace.identity.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Diagnostic SMTP endpoint for administrators.
 *
 * <p>Sends only to the authenticated administrator's own address, so it cannot
 * be used to relay mail to arbitrary recipients. The response reports the
 * outcome instead of leaking connection details or credentials.
 */
@RestController
@RequestMapping("/api/v1/admin/mail")
@Tag(name = "Admin mail", description = "Diagnostic SMTP self-test for administrators")
@SecurityRequirement(name = "bearerAuth")
public class MailTestController {

    private final MailNotificationService mailNotificationService;

    public MailTestController(MailNotificationService mailNotificationService) {
        this.mailNotificationService = mailNotificationService;
    }

    @PostMapping("/test")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Send a self-addressed test email",
            description = "Sends a test notification to the authenticated administrator's own address. "
                    + "Returns 503 when SMTP is not configured.")
    public ResponseEntity<MailTestResponse> sendTest(@AuthenticationPrincipal AuthenticatedUser principal) {
        String recipient = principal.getUsername();
        MailNotificationService.MailDeliveryResult result = mailNotificationService.sendNotification(
                recipient,
                "Release-Trace SMTP test",
                "This is a test notification from Release-Trace at " + Instant.now() + ".");

        MailTestResponse response = new MailTestResponse(
                result == MailNotificationService.MailDeliveryResult.SENT,
                result.name(),
                recipient);
        if (result == MailNotificationService.MailDeliveryResult.SENT) {
            return ResponseEntity.accepted().body(response);
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    public record MailTestResponse(boolean sent, String result, String recipient) { }
}
