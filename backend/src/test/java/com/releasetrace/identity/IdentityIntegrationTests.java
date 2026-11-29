package com.releasetrace.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = "release-trace.jwt.secret=ZGV2LW9ubHktY2hhbmdlLW1lLWZvci1yZWFsLXVzZS1jcmVkZW50aWFsLTIwMjY=")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class IdentityIntegrationTests {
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

    @Test
    void registrationLoginRefreshAndCurrentUserWork() throws Exception {
        MvcResult registration = register("Northstar", "Admin User", "admin@northstar.test");
        String accessToken = json(registration).get("accessToken").asText();
        Cookie refreshCookie = registration.getResponse().getCookie("rt_refresh");
        org.junit.jupiter.api.Assertions.assertNotNull(refreshCookie);
        org.junit.jupiter.api.Assertions.assertTrue(registration.getResponse().getHeader("Set-Cookie").contains("HttpOnly"));
        org.junit.jupiter.api.Assertions.assertTrue(registration.getResponse().getHeader("Set-Cookie").contains("SameSite=Strict"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@northstar.test"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@northstar.test\",\"password\":\"correct-horse-battery-staple\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("rt_refresh"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@northstar.test\",\"password\":\"incorrect-password\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("rt_refresh"));

        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("rt_refresh", 0));
    }

    @Test
    void unauthenticatedAndCrossTenantRequestsAreDeniedAndRolesAreEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());

        MvcResult alpha = register("Alpha", "Alpha Admin", "admin@alpha.test");
        MvcResult beta = register("Beta", "Beta Admin", "admin@beta.test");
        String alphaToken = json(alpha).get("accessToken").asText();
        String betaUserId = json(beta).path("user").path("id").asText();

        mockMvc.perform(get("/api/v1/users/{userId}", betaUserId)
                        .header("Authorization", "Bearer " + alphaToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/users").header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Developer One\",\"email\":\"dev@alpha.test\",\"password\":\"long-password-123\",\"role\":\"DEVELOPER\",\"stakeholderType\":\"DEVELOPER\",\"notificationsEnabled\":true}"))
                .andExpect(status().isCreated());

        MvcResult developerLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"dev@alpha.test\",\"password\":\"long-password-123\"}"))
                .andExpect(status().isOk()).andReturn();
        String developerToken = json(developerLogin).get("accessToken").asText();
        mockMvc.perform(post("/api/v1/users").header("Authorization", "Bearer " + developerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Another User\",\"email\":\"another@alpha.test\",\"password\":\"long-password-456\",\"role\":\"VIEWER\",\"stakeholderType\":\"CLIENT\",\"notificationsEnabled\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void releaseIngestionIsIdempotentAndTenantScoped() throws Exception {
        String alphaToken = json(register("Release Alpha", "Alpha Admin", "release-admin@alpha.test"))
                .path("accessToken").asText();
        String payload = objectMapper.createObjectNode()
                .put("provider", "GitHub-Actions")
                .put("repository", "Northstar/api")
                .put("commitSha", "a".repeat(40))
                .put("pipelineId", "run-4812")
                .toString();

        MvcResult first = mockMvc.perform(post("/api/v1/releases")
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provider").value("github-actions"))
                .andReturn();
        String releaseId = json(first).path("releaseId").asText();
        org.junit.jupiter.api.Assertions.assertTrue(releaseId.matches("RLX-[0-9A-HJKMNP-TV-Z]{12}"));

        mockMvc.perform(post("/api/v1/releases")
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.releaseId").value(releaseId));

        mockMvc.perform(get("/api/v1/releases/{releaseId}", releaseId)
                        .header("Authorization", "Bearer " + alphaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repository").value("Northstar/api"));

        String betaToken = json(register("Release Beta", "Beta Admin", "release-admin@beta.test"))
                .path("accessToken").asText();
        mockMvc.perform(get("/api/v1/releases").header("Authorization", "Bearer " + betaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/releases/{releaseId}", releaseId)
                        .header("Authorization", "Bearer " + betaToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/releases")).andExpect(status().isUnauthorized());
    }

    @Test
    void releaseInputRequiresAFullCommitHash() throws Exception {
        String token = json(register("Validation Org", "Validation Admin", "release-validation@test.test"))
                .path("accessToken").asText();
        String payload = objectMapper.createObjectNode()
                .put("provider", "github-actions")
                .put("repository", "northstar/api")
                .put("commitSha", "deadbeef")
                .put("pipelineId", "run-4813")
                .toString();

        mockMvc.perform(post("/api/v1/releases")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ciPipelineJUnitAndArtifactEvidenceAreTenantScopedAndChecksummed() throws Exception {
        String alphaToken = json(register("Evidence Alpha", "Alpha Admin", "evidence-alpha@test.test"))
                .path("accessToken").asText();
        String commitSha = "b".repeat(40);
        String releasePayload = objectMapper.createObjectNode()
                .put("provider", "gitlab")
                .put("repository", "northstar/api")
                .put("commitSha", commitSha)
                .put("pipelineId", "pipeline-42")
                .toString();
        MvcResult created = mockMvc.perform(post("/api/v1/releases")
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(releasePayload))
                .andExpect(status().isCreated()).andReturn();
        String releaseId = json(created).path("releaseId").asText();

        String pipelinePayload = objectMapper.createObjectNode()
                .put("provider", "gitlab")
                .put("pipelineId", "pipeline-42")
                .put("commitSha", commitSha)
                .put("status", "success")
                .put("ref", "main")
                .put("url", "https://gitlab.example.test/northstar/api/pipelines/42")
                .toString();
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/pipeline", releaseId)
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(pipelinePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("PIPELINE"))
                .andExpect(jsonPath("$.sha256Checksum").isNotEmpty());

        String mismatchedPipelinePayload = objectMapper.createObjectNode()
                .put("provider", "gitlab")
                .put("pipelineId", "pipeline-other")
                .put("commitSha", commitSha)
                .put("status", "success")
                .put("ref", "main")
                .toString();
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/pipeline", releaseId)
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(mismatchedPipelinePayload))
                .andExpect(status().isBadRequest());

        String junitPayload = objectMapper.createObjectNode()
                .put("provider", "gitlab")
                .put("pipelineId", "pipeline-42")
                .put("commitSha", commitSha)
                .put("reportXml", "<testsuites><testsuite tests=\"2\" failures=\"1\" errors=\"0\" skipped=\"0\" time=\"0.25\"/></testsuites>")
                .toString();
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/junit", releaseId)
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(junitPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("TEST_RESULT"))
                .andExpect(jsonPath("$.payloadJson").value(org.hamcrest.Matchers.containsString("\"failures\":1")));

        String artifactPayload = objectMapper.createObjectNode()
                .put("provider", "gitlab")
                .put("pipelineId", "pipeline-42")
                .put("commitSha", commitSha)
                .put("artifactName", "release-bundle.zip")
                .put("mediaType", "application/zip")
                .put("sizeBytes", 4096)
                .put("sha256", "c".repeat(64))
                .toString();
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/artifacts", releaseId)
                        .header("Authorization", "Bearer " + alphaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(artifactPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("BUILD"));

        String betaToken = json(register("Evidence Beta", "Beta Admin", "evidence-beta@test.test"))
                .path("accessToken").asText();
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/pipeline", releaseId)
                        .header("Authorization", "Bearer " + betaToken)
                        .contentType(MediaType.APPLICATION_JSON).content(pipelinePayload))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/releases/{releaseId}/evidence/pipeline", releaseId)
                        .contentType(MediaType.APPLICATION_JSON).content(pipelinePayload))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void openApiDescriptionAndSwaggerUiArePublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/releases'].post").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    private MvcResult register(String organization, String fullName, String email) throws Exception {
        String payload = objectMapper.createObjectNode()
        .put("organizationName", organization)
                .put("fullName", fullName)
                .put("email", email)
                .put("password", "correct-horse-battery-staple")
                .put("stakeholderType", "EXECUTIVE")
                .toString();
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(cookie().exists("rt_refresh"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
