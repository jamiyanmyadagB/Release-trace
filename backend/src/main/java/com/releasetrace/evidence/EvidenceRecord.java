package com.releasetrace.evidence;

import java.time.Instant;
import java.util.UUID;

public record EvidenceRecord(
        UUID id,
        UUID releaseRecordId,
        EvidenceType type,
        String payloadJson,
        String sha256Checksum,
        int evidenceVersion,
        String source,
        String sourceIdentifier,
        Instant collectedAt) {
}
