package com.codearena.domain.identity;

import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.RefreshTokenPort;
import com.codearena.domain.port.UserRepositoryPort;

public record UserManagementDependencies(
        UserRepositoryPort userRepository,
        RefreshTokenPort refreshTokenPort,
        AuditLogPort auditLogPort,
        ClockPort clockPort) {}
