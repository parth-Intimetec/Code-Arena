package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import java.time.Instant;

public record User(
        long id,
        String username,
        String email,
        String passwordHash,
        UserRole role,
        UserStatus status,
        int rating,
        Instant createdAt,
        Instant updatedAt) {

    public static final int DEFAULT_RATING = 1200;

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public User withRole(UserRole newRole, Instant now) {
        return new User(id, username, email, passwordHash, newRole, status, rating, createdAt, now);
    }

    public User withStatus(UserStatus newStatus, Instant now) {
        return new User(id, username, email, passwordHash, role, newStatus, rating, createdAt, now);
    }

    public User withRating(int newRating, Instant now) {
        return new User(id, username, email, passwordHash, role, status, newRating, createdAt, now);
    }
}
