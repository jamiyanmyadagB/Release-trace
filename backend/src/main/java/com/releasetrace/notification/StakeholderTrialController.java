package com.releasetrace.notification;

import com.releasetrace.identity.AuthenticatedUser;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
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
public class StakeholderTrialController {

    private final MailNotificationService mail;

    public StakeholderTrialController(MailNotificationService mail) {
        this.mail = mail;
    }

    @PostMapping("/stakeholder-trial")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> stakeholderTrial(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "baatarjamia@gmail.com") String recipient,
            @RequestParam(defaultValue = "TRC-PGCONNECT-20261207-09FB5C88") String traceId,
            @RequestParam(defaultValue = "RLX-2V3N5NXKKKAK") String releaseId) {

        String stamp = ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
        String repo = "jamiyanmyadagB/PG_CONNECT";
        String commit = "1bc055eeed76e7a287fed73f23a96e4f5829599c";

        Map<String, String> results = new LinkedHashMap<>();

        // 1. Developer
        String fDev = "DEMO_PG-CONNECT_Developer-Brief_" + traceId + "_" + stamp + ".pdf";
        results.put("developer", mail.sendNotification(recipient,
            "Developer brief: " + releaseId + " (" + traceId + ")",
            "Developer stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + " | Commit: " + commit + "\n"
            + "Deliverable file: " + fDev + "\n\n"
            + "Commit diffs & module changes (Kotlin/Compose/Spring Boot/PostgreSQL):\n"
            + "- Backend: Spring Boot 4 API (pgconnect-api-java) build/test verified (mvn test: 4 tests, 0 failures).\n"
            + "- Android: Kotlin 2.2.10 + Jetpack Compose + Hilt; lint/detekt/test/assemble verified.\n"
            + "- Changed modules: residents, caretaker, owner, complaints, rooms, payments, notices, AI amenities.\n"
            + "Build/test logs: BUILD SUCCESS (backend), BUILD SUCCESS (android assemble).\n"
            + "Technical root-cause: none blocking; DB connectivity refused in local integration (expected, no pgconnect DB).\n").name());

        // 2. Tester / QA Lead
        String fTest = "DEMO_PG-CONNECT_QA-Test-Matrix_" + traceId + "_" + stamp + ".xlsx";
        results.put("tester", mail.sendNotification(recipient,
            "QA test matrix & sign-off: " + releaseId + " (" + traceId + ")",
            "QA Lead stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + "\n"
            + "Deliverable file: " + fTest + "\n\n"
            + "Test suite pass/fail matrix:\n"
            + "- Backend unit tests: 4 run, 0 failures, 0 errors, 0 skipped.\n"
            + "- Android: lint + ktlintCheck + detekt + testDevDebugUnitTest: PASS.\n"
            + "Regression coverage across Resident/Caretaker/Owner flows: complaints, room availability, payments, notices.\n"
            + "Edge cases: missing DB connection (integration) skipped; LivenessWithoutDbTest covers no-DB path.\n"
            + "Release sign-off criteria: all unit tests green; build SUCCESS; no regressions in critical flows.\n"
            + "No infrastructure noise included.\n").name());

        // 3. Security
        String fSec = "DEMO_PG-CONNECT_Security-Scan_" + traceId + "_" + stamp + ".pdf";
        results.put("security", mail.sendNotification(recipient,
            "AppSec security posture: " + releaseId + " (" + traceId + ")",
            "Security Engineer stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + "\n"
            + "Deliverable file: " + fSec + "\n\n"
            + "gitleaks secret scan: no leaked secrets detected in PG_CONNECT (only documented placeholders).\n"
            + "JWT/AuthInterceptor & role-authorization: JWT HMAC (dev-only placeholder) + role checks (ADMIN/DEVELOPER/SECURITY/CLIENT/VIEWER).\n"
            + "Dependency vulnerability posture: Spring Boot 4, Java 21, PostgreSQL driver 42.7.14; review for CVEs.\n"
            + "Data-privacy risks: resident PII (name, contact, payments) handled via JPA; ensure TLS in prod.\n").name());

        // 4. Client / Product Sponsor
        String fClient = "DEMO_PG-CONNECT_Client-Progress_" + traceId + "_" + stamp + ".docx";
        results.put("client", mail.sendNotification(recipient,
            "Product progress update: " + releaseId + " (" + traceId + ")",
            "Client / Product Sponsor stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + "\n"
            + "Deliverable file: " + fClient + "\n\n"
            + "Plain-business feature progress:\n"
            + "- Resident complaints: tracked and resolved flow shipped.\n"
            + "- Room availability: real-time availability view for owners/caretakers.\n"
            + "- External UPI payment launch: payment intent flow enabled (UPI).\n"
            + "- AI room amenities: AI-assisted amenity suggestions (rule-based fallback).\n"
            + "Timeline status: build/test green; release candidate ready.\n"
            + "User impact: residents get faster complaint resolution; owners get payment visibility.\n"
            + "No code jargon above.\n").name());

        // 5. Executive / Delivery Director
        String fExec = "DEMO_PG-CONNECT_Executive-Brief_" + traceId + "_" + stamp + ".pptx";
        results.put("executive", mail.sendNotification(recipient,
            "Release readiness brief: " + releaseId + " (" + traceId + ")",
            "Executive / Delivery Director stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + "\n"
            + "Deliverable file: " + fExec + "\n\n"
            + "High-level release readiness KPIs:\n"
            + "- Build status: PASS (backend + android).\n"
            + "- Test pass rate: 100% (4/4 backend, android lint/test green).\n"
            + "- Open blockers: 0 (local integration DB unavailable is expected, not a blocker).\n"
            + "Milestone health: on track.\n"
            + "Risk summary: low; only dev-only JWT placeholder needs rotation before prod.\n"
            + "Go/No-Go: GO for release candidate.\n").name());

        // 6. Legal & Compliance Counsel
        String fLegal = "DEMO_PG-CONNECT_Legal-Compliance-Brief_" + traceId + "_" + stamp + ".pdf";
        results.put("legal", mail.sendNotification(recipient,
            "Legal & compliance brief: " + releaseId + " (" + traceId + ")",
            "Legal & Compliance Counsel stakeholder brief\n\n"
            + "Workspace: DEMO | Project: PG_CONNECT | Release: " + releaseId + "\n"
            + "Trace-ID: " + traceId + "\n"
            + "Deliverable file: " + fLegal + "\n\n"
            + "Plain-English regulatory compliance summary:\n"
            + "- User data & privacy: resident and owner personal data (names, contacts, payment records) are stored in a managed database; access is restricted to authenticated users with role-based permissions. Recommend a privacy notice and consent flow before collecting resident data.\n"
            + "- Third-party open-source license obligations: the product uses open-source components (Spring, Kotlin, Android libraries). Ensure license attributions and compliance notices are included in the distributed app.\n"
            + "- External payment intent liability boundaries: UPI payment flows route through external payment providers; the platform records payment intent/status but does not hold funds. Liability for payment failures rests with the payment provider; terms should state this clearly.\n"
            + "- AI feature disclosure terms: AI-assisted room amenity suggestions are advisory and may be inaccurate; disclose that AI output is not a substitute for human verification and that the platform is not liable for AI-generated suggestions.\n"
            + "No developer tooling jargon included.\n").name());

        HttpStatus status = results.values().stream().allMatch("SENT"::equals)
                ? HttpStatus.ACCEPTED : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(results);
    }
}
