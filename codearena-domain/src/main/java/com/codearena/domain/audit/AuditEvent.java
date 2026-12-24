package com.codearena.domain.audit;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.identity.AuthenticatedActor;
import java.time.Instant;
import java.util.Optional;

public record AuditEvent(
        long id,
        Optional<Long> actorUserId,
        Optional<UserRole> actorRole,
        AuditAction action,
        String resourceType,
        String resourceId,
        String metadataJson,
        String ipAddress,
        Instant createdAt) {

    public record Target(String type, String id, String metadataJson) {}

    public static AuditEvent forActor(
            AuthenticatedActor actor, Target target, AuditRecordContext context) {
        return new AuditEvent(
                0L,
                Optional.of(actor.userId()),
                Optional.of(actor.role()),
                context.action(),
                target.type(),
                target.id(),
                target.metadataJson(),
                context.requestContext().ipAddress(),
                context.timestamp());
    }

    public static AuditEvent anonymous(Target target, AuditRecordContext context) {
        return new AuditEvent(
                0L,
                Optional.empty(),
                Optional.empty(),
                context.action(),
                target.type(),
                target.id(),
                target.metadataJson(),
                context.requestContext().ipAddress(),
                context.timestamp());
    }

    public record AuditRecordContext(
            AuditAction action, RequestContext requestContext, Instant timestamp) {}
}
