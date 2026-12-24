package com.codearena.backend.security;

import com.codearena.backend.config.JwtProperties;
import com.codearena.contracts.identity.UserRole;
import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.identity.TokenClaims;
import com.codearena.domain.identity.User;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.TokenProviderPort;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProviderAdapter implements TokenProviderPort {

    private static final int MIN_SECRET_BYTES = 32;
    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final long SECONDS_PER_DAY = 86_400L;

    private final SecretKey signingKey;
    private final String issuer;
    private final long accessTokenTtlSeconds;
    private final long refreshTokenTtlSeconds;
    private final ClockPort clockPort;
    private final SecureRandom secureRandom = new SecureRandom();

    public JwtTokenProviderAdapter(JwtProperties properties, ClockPort clockPort) {
        this.signingKey = deriveKey(properties.secret());
        this.issuer = properties.issuer();
        this.accessTokenTtlSeconds = properties.accessTokenTtlMinutes() * SECONDS_PER_MINUTE;
        this.refreshTokenTtlSeconds = properties.refreshTokenTtlDays() * SECONDS_PER_DAY;
        this.clockPort = clockPort;
    }

    @Override
    public String issueAccessToken(User user, Instant now) {
        Instant expiresAt = now.plusSeconds(accessTokenTtlSeconds);
        return Jwts.builder()
                .issuer(issuer)
                .subject(Long.toString(user.id()))
                .claim("username", user.username())
                .claim("role", user.role().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    @Override
    public TokenClaims parseAccessToken(String token) {
        try {
            Claims claims =
                    Jwts.parser()
                            .verifyWith(signingKey)
                            .requireIssuer(issuer)
                            .clock(() -> Date.from(clockPort.now()))
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();
            return toTokenClaims(claims);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidTokenException("Access token is invalid or expired");
        }
    }

    @Override
    public long accessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }

    @Override
    public String generateRefreshToken() {
        byte[] buffer = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    @Override
    public String hashRefreshToken(String rawRefreshToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawRefreshToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    @Override
    public long refreshTokenTtlSeconds() {
        return refreshTokenTtlSeconds;
    }

    private SecretKey deriveKey(String rawSecret) {
        if (rawSecret == null || rawSecret.isBlank()) {
            throw new IllegalStateException("JWT secret must be configured via JWT_SECRET");
        }
        byte[] keyBytes = rawSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes long");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private TokenClaims toTokenClaims(Claims claims) {
        long userId = Long.parseLong(claims.getSubject());
        String username = claims.get("username", String.class);
        UserRole role = UserRole.valueOf(claims.get("role", String.class));
        return new TokenClaims(
                userId,
                username,
                role,
                claims.getIssuedAt().toInstant(),
                claims.getExpiration().toInstant());
    }
}
