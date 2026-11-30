package com.releasetrace.feedback;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.mail.javamail.JavaMailSender;

@SpringBootTest(properties = {
        "release-trace.jwt.secret=ZGV2LW9ubHktY2hhbmdlLW1lLWZvci1yZWFsLXVzZS1jcmVkZW50aWFsLTIwMjY=",
        "spring.mail.host=smtp.example.test",
        "APP_PUBLIC_URL=http://localhost:5173",
        "management.health.mail.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class FeedbackIntegrationTests {
    private static final Pattern FEEDBACK_LINK = Pattern.compile("/feedback/([A-Za-z0-9_-]{43})");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbcTemplate;
    @MockBean JavaMailSender mailSender;

    @BeforeEach
    void configureMailSender() throws Exception {
        doNothing().when(mailSender).send(any(MimeMessage.class));
        org.mockito.Mockito.when(mailSender.createMimeMessage()).thenAnswer(ignored ->
                new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void adminRequestTargetsEnabledStakeholdersAndResponseIsSingleUse() throws Exception {
        String adminEmail = uniqueEmail("admin");
        Registration owner = register("Feedback Org", adminEmail);
        jdbcTemplate.update("UPDATE users SET notifications_enabled = FALSE WHERE email = ?", adminEmail);
        createStakeholder(owner.accessToken(), uniqueEmail("client"), "CLIENT", true);
        Release release = createRelease(owner.accessToken());

        mockMvc.perform(post("/api/v1/releases/{releaseId}/feedback-requests", release.releaseId())
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eligibleRecipients").value(1))
                .andExpect(jsonPath("$.requested").value(1))
                .andExpect(jsonPath("$.emailSent").value(1));

        MimeMessage sentMessage = captureOneMail();
        String body = bodyText(sentMessage);
        org.junit.jupiter.api.Assertions.assertEquals("[" + release.releaseId() + "] How did this release go?",
                sentMessage.getSubject());
        org.junit.jupiter.api.Assertions.assertTrue(body.contains(release.releaseId()));
        org.junit.jupiter.api.Assertions.assertFalse(body.contains(release.commitSha()));
        org.junit.jupiter.api.Assertions.assertFalse(body.contains(release.pipelineId()));
        String token = tokenFromBody(body);

        mockMvc.perform(get("/api/v1/feedback/public/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("OPEN"))
                .andExpect(jsonPath("$.releaseId").value(release.releaseId()));

        mockMvc.perform(post("/api/v1/feedback/public/{token}/response", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":6,\"category\":\"QUALITY\",\"comment\":\"bad rating\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/feedback/public/{token}/response", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"category\":\"QUALITY\",\"comment\":\"<script>alert(1)</script>\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/feedback/public/{token}/response", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"category\":\"OTHER\",\"comment\":\"duplicate\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/feedback/summary")
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responseCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(5.0))
                .andExpect(jsonPath("$.latestComments[0].comment").value("<script>alert(1)</script>"));

        mockMvc.perform(post("/api/v1/releases/{releaseId}/feedback-requests", release.releaseId())
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requested").value(0))
                .andExpect(jsonPath("$.alreadyActive").value(1));
    }

    @Test
    void requestForAnotherOrganizationsReleaseIsNotFound() throws Exception {
        Registration alpha = register("Alpha " + UUID.randomUUID(), uniqueEmail("alpha"));
        Registration beta = register("Beta " + UUID.randomUUID(), uniqueEmail("beta"));
        Release release = createRelease(alpha.accessToken());

        mockMvc.perform(post("/api/v1/releases/{releaseId}/feedback-requests", release.releaseId())
                        .header("Authorization", "Bearer " + beta.accessToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void expiredLinksAreMarkedAndRejected() throws Exception {
        String adminEmail = uniqueEmail("expiry-admin");
        Registration owner = register("Expiry Org " + UUID.randomUUID(), adminEmail);
        jdbcTemplate.update("UPDATE users SET notifications_enabled = FALSE WHERE email = ?", adminEmail);
        createStakeholder(owner.accessToken(), uniqueEmail("expiry-client"), "CLIENT", true);
        Release release = createRelease(owner.accessToken());
        mockMvc.perform(post("/api/v1/releases/{releaseId}/feedback-requests", release.releaseId())
                        .header("Authorization", "Bearer " + owner.accessToken()))
                .andExpect(status().isCreated());
        String token = tokenFromBody(bodyText(captureOneMail()));
        String hash = sha256(token);
        jdbcTemplate.update("UPDATE feedback_requests SET expires_at = ? WHERE token_hash = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(1)), hash);

        mockMvc.perform(get("/api/v1/feedback/public/{token}", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("EXPIRED"));
        mockMvc.perform(post("/api/v1/feedback/public/{token}/response", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":3,\"category\":\"OTHER\"}"))
                .andExpect(status().isGone());
        org.junit.jupiter.api.Assertions.assertEquals("EXPIRED", jdbcTemplate.queryForObject(
                "SELECT status FROM feedback_requests WHERE token_hash = ?", String.class, hash));
    }

    private Registration register(String organization, String email) throws Exception {
        String payload = objectMapper.createObjectNode()
                .put("organizationName", organization)
                .put("fullName", "Feedback Admin")
                .put("email", email)
                .put("password", "correct-horse-battery-staple")
                .put("stakeholderType", "EXECUTIVE")
                .toString();
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andReturn();
        return new Registration(json(result).path("accessToken").asText());
    }

    private void createStakeholder(String accessToken, String email, String stakeholderType,
                                   boolean notificationsEnabled) throws Exception {
        String payload = objectMapper.createObjectNode()
                .put("fullName", "Feedback Stakeholder")
                .put("email", email)
                .put("password", "stakeholder-password-123")
                .put("role", "CLIENT")
                .put("stakeholderType", stakeholderType)
                .put("notificationsEnabled", notificationsEnabled)
                .toString();
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated());
    }

    private Release createRelease(String accessToken) throws Exception {
        String commitSha = "d".repeat(40);
        String pipelineId = "feedback-" + UUID.randomUUID();
        String payload = objectMapper.createObjectNode()
                .put("provider", "github-actions")
                .put("repository", "Acme/release-trace")
                .put("commitSha", commitSha)
                .put("pipelineId", pipelineId)
                .toString();
        MvcResult result = mockMvc.perform(post("/api/v1/releases")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andReturn();
        return new Release(json(result).path("releaseId").asText(), commitSha, pipelineId);
    }

    private MimeMessage captureOneMail() throws Exception {
        org.mockito.ArgumentCaptor<MimeMessage> captor = org.mockito.ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

    private static String bodyText(Part part) throws Exception {
        Object content = part.getContent();
        if (content instanceof String text) {
            return text;
        }
        if (content instanceof Multipart multipart) {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                text.append(bodyText(bodyPart)).append('\n');
            }
            return text.toString();
        }
        return "";
    }

    private static String tokenFromBody(String body) {
        Matcher matcher = FEEDBACK_LINK.matcher(body);
        if (!matcher.find()) {
            throw new AssertionError("No feedback token found in captured email body");
        }
        return matcher.group(1);
    }

    private String uniqueEmail(String prefix) {
        return prefix + "." + UUID.randomUUID() + "@example.test";
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private record Registration(String accessToken) { }
    private record Release(String releaseId, String commitSha, String pipelineId) { }
}
