package com.releasetrace.integration.github;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class GitHubSignatureVerifierTest {
    private static final String SECRET = "local-test-webhook-secret";

    @Test
    void acceptsSignatureForUnmodifiedRawBody() throws Exception {
        byte[] body = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        GitHubSignatureVerifier verifier = new GitHubSignatureVerifier(SECRET);

        assertTrue(verifier.isValid(body, sign(body)));
    }

    @Test
    void rejectsTamperedBodyAndMalformedSignature() throws Exception {
        byte[] original = "{\"action\":\"opened\"}".getBytes(StandardCharsets.UTF_8);
        byte[] tampered = "{\"action\":\"closed\"}".getBytes(StandardCharsets.UTF_8);
        GitHubSignatureVerifier verifier = new GitHubSignatureVerifier(SECRET);

        assertFalse(verifier.isValid(tampered, sign(original)));
        assertFalse(verifier.isValid(original, "sha1=00"));
    }

    @Test
    void rejectsAllDeliveriesWhenSecretIsNotConfigured() throws Exception {
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        assertFalse(new GitHubSignatureVerifier(" ").isValid(body, sign(body)));
    }

    private String sign(byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }
}
