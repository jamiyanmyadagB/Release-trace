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
