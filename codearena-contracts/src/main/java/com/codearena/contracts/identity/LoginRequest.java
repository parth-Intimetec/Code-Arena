package com.codearena.contracts.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Username or email is required")
                @Size(max = 160, message = "Identifier must not exceed 160 characters")
                String identifier,
        @NotBlank(message = "Password is required")
                @Size(max = 128, message = "Password must not exceed 128 characters")
                String password) {}
