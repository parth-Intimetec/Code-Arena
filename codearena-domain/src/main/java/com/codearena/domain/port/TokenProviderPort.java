package com.codearena.domain.port;

import com.codearena.domain.identity.TokenClaims;
import com.codearena.domain.identity.User;
import java.time.Instant;

public interface TokenProviderPort {

    String issueAccessToken(User user, Instant now);

    TokenClaims parseAccessToken(String token);

    long accessTokenTtlSeconds();

    String generateRefreshToken();

    String hashRefreshToken(String rawRefreshToken);

    long refreshTokenTtlSeconds();
}
