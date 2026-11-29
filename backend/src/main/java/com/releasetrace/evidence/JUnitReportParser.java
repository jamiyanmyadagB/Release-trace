package com.releasetrace.evidence;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

public class JUnitReportParser {
    private static final int MAX_XML_BYTES = 5 * 1024 * 1024;

    public JUnitSummary parse(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new IllegalArgumentException("JUnit XML must be present and no larger than 5 MiB");
        }
        if (xml.getBytes(StandardCharsets.UTF_8).length > MAX_XML_BYTES) {
            throw new IllegalArgumentException("JUnit XML must be present and no larger than 5 MiB");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            Element root = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml))).getDocumentElement();
            String rootName = root.getTagName();
            if ("testsuite".equals(rootName)) {
                return summary(root, 1, sha256(xml));
            }
            if (!"testsuites".equals(rootName)) {
                throw new IllegalArgumentException("JUnit XML root must be testsuite or testsuites");
            }

            int suites = 0;
            int tests = 0;
            int failures = 0;
            int errors = 0;
            int skipped = 0;
            double durationSeconds = 0.0;
            for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (child instanceof Element suite && "testsuite".equals(suite.getTagName())) {
                    JUnitSummary item = summary(suite, 1, "");
                    suites += item.suiteCount();
                    tests += item.tests();
                    failures += item.failures();
                    errors += item.errors();
                    skipped += item.skipped();
                    durationSeconds += item.durationSeconds();
                }
            }
            if (suites == 0) {
                JUnitSummary rootSummary = summary(root, 0, sha256(xml));
                return new JUnitSummary(rootSummary.tests(), rootSummary.failures(), rootSummary.errors(),
                        rootSummary.skipped(), rootSummary.durationSeconds(), 0, rootSummary.reportSha256());
            }
            return new JUnitSummary(tests, failures, errors, skipped, durationSeconds, suites, sha256(xml));
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("JUnit XML is invalid or could not be parsed securely", exception);
        }
    }

    private JUnitSummary summary(Element suite, int suites, String checksum) {
        int tests = integerAttribute(suite, "tests", true);
        int failures = integerAttribute(suite, "failures", false);
        int errors = integerAttribute(suite, "errors", false);
        int skipped = integerAttribute(suite, "skipped", false);
        String time = suite.getAttribute("time");
        double duration = time.isBlank() ? 0.0 : Double.parseDouble(time);
        if (!Double.isFinite(duration) || duration < 0) {
            throw new IllegalArgumentException("JUnit suite duration must be a non-negative finite number");
        }
        return new JUnitSummary(tests, failures, errors, skipped, duration, suites, checksum);
    }

    private int integerAttribute(Element element, String name, boolean required) {
        String value = element.getAttribute(name);
        if (value.isBlank() && !required) {
            return 0;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 0) {
                throw new IllegalArgumentException("JUnit count attributes must be non-negative");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("JUnit suite is missing a valid " + name + " count", exception);
        }
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record JUnitSummary(int tests, int failures, int errors, int skipped,
                               double durationSeconds, int suiteCount, String reportSha256) { }
}
