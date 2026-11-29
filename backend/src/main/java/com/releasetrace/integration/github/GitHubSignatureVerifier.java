package com.releasetrace.integration.github;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GitHubSignatureVerifier {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final String secret;

    public GitHubSignatureVerifier(
            @Value("${release-trace.webhook.github-secret:}") String secret) {
        this.secret = secret;
    }

    public boolean isValid(byte[] rawPayload, String signatureHeader) {
        if (secret == null || secret.isBlank() || rawPayload == null || signatureHeader == null
                || !signatureHeader.matches("sha256=[0-9a-fA-F]{64}")) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            String expected = "sha256=" + HexFormat.of().formatHex(mac.doFinal(rawPayload));
            byte[] expectedBytes = expected.getBytes(StandardCharsets.US_ASCII);
            byte[] suppliedBytes = signatureHeader.toLowerCase(java.util.Locale.ROOT)
                    .getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expectedBytes, suppliedBytes);
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }
}
