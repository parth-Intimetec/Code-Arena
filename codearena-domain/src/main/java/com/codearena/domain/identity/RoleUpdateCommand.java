package com.codearena.domain.identity;

import com.codearena.contracts.identity.UserRole;

public record RoleUpdateCommand(long targetUserId, UserRole newRole) {}
