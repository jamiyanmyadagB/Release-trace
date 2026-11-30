package com.releasetrace.evidence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvidenceService {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public EvidenceService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EvidenceRecord append(UUID releaseRecordId, EvidenceType type, String payloadJson,
                                 String source, String sourceIdentifier) {
        if (releaseRecordId == null || type == null || payloadJson == null || payloadJson.isBlank()
                || source == null || source.isBlank() || source.length() > 64
                || sourceIdentifier == null || sourceIdentifier.isBlank() || sourceIdentifier.length() > 255) {
            throw new IllegalArgumentException("Evidence fields must be present and within their size limits");
        }
        try {
            if (objectMapper.readTree(payloadJson) == null) {
                throw new IllegalArgumentException("Evidence payload must be valid JSON");
            }
        } catch (java.io.IOException exception) {
            throw new IllegalArgumentException("Evidence payload must be valid JSON", exception);
        }

        lockRelease(releaseRecordId);
        String checksum = sha256(payloadJson.getBytes(StandardCharsets.UTF_8));
        List<EvidenceRecord> latestVersions = jdbcTemplate.query("""
                SELECT id, release_record_id, evidence_type, payload::text AS payload_json,
                       checksum, evidence_version, source, source_identifier, collected_at
                FROM evidence_records
                WHERE release_record_id = ? AND evidence_type = ? AND source = ? AND source_identifier = ?
                ORDER BY evidence_version DESC
                LIMIT 1
                """, (result, row) -> new EvidenceRecord(
                result.getObject("id", UUID.class),
                result.getObject("release_record_id", UUID.class),
                EvidenceType.valueOf(result.getString("evidence_type")),
                result.getString("payload_json"),
                result.getString("checksum").trim(),
                result.getInt("evidence_version"),
                result.getString("source"),
                result.getString("source_identifier"),
                result.getTimestamp("collected_at").toInstant()),
                releaseRecordId, type.name(), source, sourceIdentifier);

        if (!latestVersions.isEmpty()) {
            EvidenceRecord latest = latestVersions.get(0);
            if (latest.sha256Checksum().equals(checksum)) {
                return latest;
            }
        }
        int nextVersion = latestVersions.isEmpty() ? 1 : latestVersions.get(0).evidenceVersion() + 1;
        UUID evidenceId = UUID.randomUUID();
        Instant collectedAt = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO evidence_records
                    (id, release_record_id, evidence_type, payload, checksum, evidence_version,
                     source, source_identifier, collected_at)
                VALUES (?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?)
                """, evidenceId, releaseRecordId, type.name(), payloadJson, checksum, nextVersion,
                source, sourceIdentifier, Timestamp.from(collectedAt));
        return new EvidenceRecord(evidenceId, releaseRecordId, type, payloadJson, checksum,
                nextVersion, source, sourceIdentifier, collectedAt);
    }

    @Transactional(readOnly = true)
    public List<EvidenceRecord> listForRelease(UUID releaseRecordId) {
        return jdbcTemplate.query("""
                SELECT id, release_record_id, evidence_type, payload::text AS payload_json,
                       checksum, evidence_version, source, source_identifier, collected_at
                FROM evidence_records
                WHERE release_record_id = ?
                ORDER BY collected_at DESC, evidence_type, evidence_version DESC
                """, (result, row) -> new EvidenceRecord(
                result.getObject("id", UUID.class),
                result.getObject("release_record_id", UUID.class),
                EvidenceType.valueOf(result.getString("evidence_type")),
                result.getString("payload_json"),
                result.getString("checksum").trim(),
                result.getInt("evidence_version"),
                result.getString("source"),
                result.getString("source_identifier"),
                result.getTimestamp("collected_at").toInstant()), releaseRecordId);
    }

    private void lockRelease(UUID releaseRecordId) {
        try {
            jdbcTemplate.queryForObject("SELECT id FROM release_records WHERE id = ? FOR UPDATE",
                    UUID.class, releaseRecordId);
        } catch (EmptyResultDataAccessException exception) {
            throw new IllegalArgumentException("Release record does not exist", exception);
        }
    }

    private String sha256(byte[] payload) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(payload));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
