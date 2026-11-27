package com.releasetrace.identity;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final SecretKey signingKey;
    private final Duration accessLifetime;
    private final Duration refreshLifetime;

    public JwtService(
            @Value("${release-trace.jwt.secret}") String base64Secret,
            @Value("${release-trace.jwt.access-token-minutes:15}") long accessMinutes,
            @Value("${release-trace.jwt.refresh-token-days:7}") long refreshDays) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(base64Secret));
        this.accessLifetime = Duration.ofMinutes(accessMinutes);
        this.refreshLifetime = Duration.ofDays(refreshDays);
    }

    public String createAccessToken(AppUser user) {
        return createToken(user, "access", accessLifetime);
    }

    public String createRefreshToken(AppUser user) {
        return createToken(user, "refresh", refreshLifetime);
    }

    public long getAccessLifetimeSeconds() {
        return accessLifetime.toSeconds();
    }

    public UUID readRefreshUserId(String token) {
        Claims claims = readClaims(token, "refresh");
        return UUID.fromString(claims.getSubject());
    }

    public UUID readAccessUserId(String token) {
        Claims claims = readClaims(token, "access");
        return UUID.fromString(claims.getSubject());
    }

    private String createToken(AppUser user, String type, Duration lifetime) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("organization_id", user.getOrganizationId().toString())
                .claim("role", user.getRole().name())
                .claim("token_type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(lifetime)))
                .signWith(signingKey)
                .compact();
    }

    private Claims readClaims(String token, String expectedType) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        if (!expectedType.equals(claims.get("token_type", String.class))) {
            throw new IllegalArgumentException("Unexpected token type");
        }
        return claims;
    }
}
