package com.releasetrace.notification;

import com.releasetrace.identity.AuthenticatedUser;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/mail")
public class MailTrialController {

    private final EmailTemplateService templates;

    public MailTrialController(EmailTemplateService templates) {
        this.templates = templates;
    }

    @PostMapping("/trial")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> trial(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "baajarjamia@gmail.com") String recipient) {
        Map<String, String> results = new LinkedHashMap<>();
        results.put("digest", templates.sendDigest(recipient, "RLX-TRIAL0000000", "trial/repo", "github").name());
        results.put("technical", templates.sendTechnical(recipient, "RLX-TRIAL0000000",
                "0000000000000000000000000000000000000000", "trial-pipeline").name());
        results.put("alert", templates.sendAlert(recipient, "RLX-TRIAL0000000", "trial alert").name());
        HttpStatus status = results.values().stream().allMatch("SENT"::equals)
                ? HttpStatus.ACCEPTED : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(results);
    }
}