package com.codearena.contracts.identity;

import java.time.Instant;

public record AdminUserSummaryResponse(
        long id, String username, String email, UserRole role, int eloRating, Instant createdAt) {}
