package com.releasetrace.release;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ReleaseIdGeneratorTest {
    private static final Pattern EXPECTED_FORMAT = Pattern.compile("RLX-[0-9A-HJKMNP-TV-Z]{12}");

    @Test
    void generatesTenThousandUniqueCrockfordBase32Ids() {
        ReleaseIdGenerator generator = new ReleaseIdGenerator();
        Set<String> generated = new HashSet<>();

        for (int index = 0; index < 10_000; index++) {
            String releaseId = generator.generate();
            assertTrue(EXPECTED_FORMAT.matcher(releaseId).matches(), "Invalid release ID: " + releaseId);
            generated.add(releaseId);
        }

        assertEquals(10_000, generated.size(), "A collision occurred in the 10,000-ID sample");
    }
}
