package com.codearena.contracts.identity;

import java.time.Instant;

public record UserProfileResponse(
        long id,
        String username,
        String email,
        UserRole role,
        UserStatus status,
        int rating,
        Instant createdAt,
        Instant updatedAt) {}
