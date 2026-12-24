package com.codearena.contracts.identity;

import jakarta.validation.constraints.NotNull;

public record UpdateUserRoleRequest(@NotNull(message = "Role is required") UserRole role) {}
