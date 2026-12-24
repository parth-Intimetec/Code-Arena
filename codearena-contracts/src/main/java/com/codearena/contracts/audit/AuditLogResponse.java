package com.codearena.contracts.audit;

import com.codearena.contracts.identity.UserRole;
import java.time.Instant;

public record AuditLogResponse(
        long id,
        Long actorUserId,
        UserRole actorRole,
        AuditAction action,
        String resourceType,
        String resourceId,
        String metadataJson,
        String ipAddress,
        Instant createdAt) {}
