package com.codearena.backend.persistence;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.domain.audit.AuditEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "audit_logs")
public class AuditLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", length = 30)
    private UserRole actorRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 64)
    private AuditAction action;

    @Column(name = "resource_type", nullable = false, length = 40)
    private String resourceType;

    @Column(name = "resource_id", length = 64)
    private String resourceId;

    @Column(name = "metadata_json", length = 4000)
    private String metadataJson;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuditLogJpaEntity() {}

    public static AuditLogJpaEntity fromDomain(AuditEvent event) {
        AuditLogJpaEntity entity = new AuditLogJpaEntity();
        entity.actorUserId = event.actorUserId().orElse(null);
        entity.actorRole = event.actorRole().orElse(null);
        entity.action = event.action();
        entity.resourceType = event.resourceType();
        entity.resourceId = event.resourceId();
        entity.metadataJson = event.metadataJson();
        entity.ipAddress = event.ipAddress();
        entity.createdAt = event.createdAt();
        return entity;
    }

    public AuditEvent toDomain() {
        return new AuditEvent(
                id,
                Optional.ofNullable(actorUserId),
                Optional.ofNullable(actorRole),
                action,
                resourceType,
                resourceId,
                metadataJson,
                ipAddress,
                createdAt);
    }
}
