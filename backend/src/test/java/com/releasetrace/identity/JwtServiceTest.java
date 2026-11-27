package com.releasetrace.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String TEST_SECRET = "ZGV2LW9ubHktY2hhbmdlLW1lLWZvci1yZWFsLXVzZS1jcmVkZW50aWFsLTIwMjY=";

    @Test
    void accessAndRefreshTokensAreSignedAndCannotBeSubstituted() {
        JwtService jwt = new JwtService(TEST_SECRET, 15, 7);
        Organization organization = new Organization("Test Org");
        AppUser user = new AppUser(organization, "Test User", "test@example.test", "not-a-real-password-hash",
                Role.ADMIN, StakeholderType.EXECUTIVE, true);

        String accessToken = jwt.createAccessToken(user);
        String refreshToken = jwt.createRefreshToken(user);

        assertEquals(user.getId(), jwt.readAccessUserId(accessToken));
        assertEquals(user.getId(), jwt.readRefreshUserId(refreshToken));
        assertThrows(RuntimeException.class, () -> jwt.readRefreshUserId(accessToken));
        assertThrows(RuntimeException.class, () -> jwt.readAccessUserId(refreshToken));
        assertEquals(15 * 60, jwt.getAccessLifetimeSeconds());
    }

    @Test
    void malformedTokenIsNotAccepted() {
        JwtService jwt = new JwtService(TEST_SECRET, 15, 7);
        assertThrows(RuntimeException.class, () -> jwt.readAccessUserId("not.a.jwt"));
    }
}
