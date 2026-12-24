package com.codearena.contracts.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequest(
        @NotBlank(message = "Refresh token is required")
                @Size(max = 512, message = "Refresh token exceeds maximum length")
                String refreshToken) {}
