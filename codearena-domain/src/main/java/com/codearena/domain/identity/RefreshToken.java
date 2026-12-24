package com.codearena.domain.identity;

import java.time.Instant;
import java.util.Optional;

public record RefreshToken(
        long id,
        long userId,
        String tokenHash,
        Instant expiresAt,
        Optional<Instant> revokedAt,
        Instant createdAt) {

    public boolean isRevoked() {
        return revokedAt.isPresent();
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isActive(Instant now) {
        return !isRevoked() && !isExpired(now);
    }
}
