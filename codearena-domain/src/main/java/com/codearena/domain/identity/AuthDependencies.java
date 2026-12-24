package com.codearena.domain.identity;

import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.RefreshTokenPort;
import com.codearena.domain.port.TokenProviderPort;
import com.codearena.domain.port.UserRepositoryPort;

public record AuthDependencies(
        UserRepositoryPort userRepository,
        RefreshTokenPort refreshTokenPort,
        PasswordHasherPort passwordHasher,
        TokenProviderPort tokenProvider,
        AuditLogPort auditLogPort,
        ClockPort clockPort,
        IdentityValidationPolicy validationPolicy) {}
