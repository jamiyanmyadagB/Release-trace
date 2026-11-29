package com.releasetrace.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
        "release-trace.jwt.secret=ZGV2LW9ubHktY2hhbmdlLW1lLWZvci1yZWFsLXVzZS1jcmVkZW50aWFsLTIwMjY=",
        "spring.rabbitmq.dynamic=false"
})
@Testcontainers(disabledWithoutDocker = true)
class EvidenceServiceIntegrationTests {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired EvidenceService evidenceService;

    @Test
    void changedEvidenceCreatesANewVersionAndRowsCannotBeUpdatedOrDeleted() {
        UUID releaseRecordId = createRelease();
        EvidenceRecord versionOne = evidenceService.append(releaseRecordId, EvidenceType.PIPELINE,
                "{\"status\":\"queued\"}", "github", "workflow_run:4812");
        EvidenceRecord sameContent = evidenceService.append(releaseRecordId, EvidenceType.PIPELINE,
                "{\"status\":\"queued\"}", "github", "workflow_run:4812");
        EvidenceRecord versionTwo = evidenceService.append(releaseRecordId, EvidenceType.PIPELINE,
                "{\"status\":\"completed\"}", "github", "workflow_run:4812");

        assertEquals(1, versionOne.evidenceVersion());
        assertEquals(versionOne.evidenceVersion(), sameContent.evidenceVersion());
        assertEquals(2, versionTwo.evidenceVersion());
        assertNotEquals(versionOne.sha256Checksum(), versionTwo.sha256Checksum());
        assertEquals(2, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM evidence_records WHERE release_record_id = ?", Integer.class, releaseRecordId));

        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "UPDATE evidence_records SET checksum = ? WHERE id = ?", "0".repeat(64), versionOne.id()));
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "DELETE FROM evidence_records WHERE id = ?", versionOne.id()));
    }

    private UUID createRelease() {
        UUID organizationId = UUID.randomUUID();
        UUID releaseRecordId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("INSERT INTO organizations (id, name, created_at) VALUES (?, ?, ?)",
                organizationId, "Evidence Test Organization", Timestamp.from(now));
        jdbcTemplate.update("""
                INSERT INTO release_records
                    (id, release_id, organization_id, provider, repository_name, commit_sha, pipeline_id, created_at)
                VALUES (?, ?, ?, 'github', 'northstar/api', ?, ?, ?)
                """, releaseRecordId, "RLX-0123456789AB", organizationId,
                "a".repeat(40), UUID.randomUUID().toString(), Timestamp.from(now));
        return releaseRecordId;
    }
}
