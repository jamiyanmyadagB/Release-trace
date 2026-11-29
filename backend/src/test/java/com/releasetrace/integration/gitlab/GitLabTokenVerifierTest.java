package com.releasetrace.integration.gitlab;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GitLabTokenVerifierTest {
    @Test
    void acceptsOnlyTheConfiguredToken() {
        GitLabTokenVerifier verifier = new GitLabTokenVerifier("local-token-value");

        assertTrue(verifier.isValid("local-token-value"));
        assertFalse(verifier.isValid("different-token"));
        assertFalse(verifier.isValid(null));
        assertFalse(verifier.isValid(""));
    }

    @Test
    void blankConfigurationFailsClosed() {
        assertFalse(new GitLabTokenVerifier("").isValid("local-token-value"));
        assertFalse(new GitLabTokenVerifier(null).isValid("local-token-value"));
    }
}
