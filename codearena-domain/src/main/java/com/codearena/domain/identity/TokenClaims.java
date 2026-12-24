package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserRole;
import java.time.Instant;

public record TokenClaims(
        long userId, String username, UserRole role, Instant issuedAt, Instant expiresAt) {}
