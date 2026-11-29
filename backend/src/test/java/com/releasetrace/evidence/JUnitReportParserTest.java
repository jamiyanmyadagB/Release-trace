package com.releasetrace.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class JUnitReportParserTest {
    private final JUnitReportParser parser = new JUnitReportParser();

    @Test
    void aggregatesDirectSuitesAndChecksumsExactXml() throws Exception {
        String xml = "<testsuites tests=\"100\"><testsuite tests=\"3\" failures=\"1\" errors=\"0\" skipped=\"1\" time=\"1.5\"/>"
                + "<testsuite tests=\"2\" failures=\"0\" errors=\"1\" skipped=\"0\" time=\"0.5\"/></testsuites>";

        JUnitReportParser.JUnitSummary result = parser.parse(xml);

        assertEquals(5, result.tests());
        assertEquals(1, result.failures());
        assertEquals(1, result.errors());
        assertEquals(1, result.skipped());
        assertEquals(2.0, result.durationSeconds());
        assertEquals(2, result.suiteCount());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(xml.getBytes(StandardCharsets.UTF_8))), result.reportSha256());
    }

    @Test
    void rejectsDoctypeAndExternalEntityXml() {
        String xml = "<!DOCTYPE testsuite [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"
                + "<testsuite tests=\"1\"><testcase name=\"&x;\"/></testsuite>";

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> parser.parse(xml));

        assertTrue(error.getMessage().contains("JUnit XML"));
    }

    @Test
    void rejectsInvalidRootAndOversizedReport() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse("<root/>"));
        String oversizedXml = "<testsuite tests=\"0\"/>" + " ".repeat(5 * 1024 * 1024);
        assertThrows(IllegalArgumentException.class, () -> parser.parse(oversizedXml));
    }

    @Test
    void rejectsUtf8ByteLimitEvenWhenCharacterCountIsBelowFiveMiB() {
        String xml = "<testsuite tests=\"1\"><testcase name=\""
                + "\u00e9".repeat(5 * 1024 * 1024 / 2 + 1)
                + "\"/></testsuite>";

        assertTrue(xml.length() < 5 * 1024 * 1024);
        assertThrows(IllegalArgumentException.class, () -> parser.parse(xml));
    }
}
