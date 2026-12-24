package com.codearena.contracts.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Username is required")
                @Size(min = 3, max = 40, message = "Username must be between 3 and 40 characters")
                @Pattern(
                        regexp = "^[a-zA-Z0-9_]+$",
                        message = "Username may contain only letters, digits, and underscores")
                String username,
        @NotBlank(message = "Email is required")
                @Email(message = "Email must be valid")
                @Size(max = 160, message = "Email must not exceed 160 characters")
                String email,
        @NotBlank(message = "Password is required")
                @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
                String password) {}
