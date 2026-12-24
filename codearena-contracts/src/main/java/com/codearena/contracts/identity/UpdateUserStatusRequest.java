package com.codearena.contracts.identity;

import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(@NotNull(message = "Status is required") UserStatus status) {}
