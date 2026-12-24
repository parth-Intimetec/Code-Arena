package com.codearena.domain.port;

import com.codearena.domain.identity.RefreshToken;
import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenPort {

    RefreshToken save(RefreshToken token);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void revokeById(long id, Instant revokedAt);

    void revokeAllActiveByUserId(long userId, Instant revokedAt);
}
