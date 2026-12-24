package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserRole;
import java.util.Optional;

public record UserFilter(Optional<String> searchQuery, Optional<UserRole> role) {

    public static UserFilter empty() {
        return new UserFilter(Optional.empty(), Optional.empty());
    }
}
