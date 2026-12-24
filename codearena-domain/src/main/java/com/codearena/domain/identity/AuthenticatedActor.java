package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserRole;

public record AuthenticatedActor(long userId, String username, UserRole role) {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean canAuthorProblems() {
        return role == UserRole.PROBLEM_AUTHOR || role == UserRole.ADMIN;
    }
}
