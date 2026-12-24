package com.codearena.domain.identity;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AccountSuspendedException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.exception.ResourceNotFoundException;
import java.time.Instant;

public class UserManagementService {

    private final UserManagementDependencies deps;

    public UserManagementService(UserManagementDependencies deps) {
        this.deps = deps;
    }

    public User getOwnProfile(AuthenticatedActor actor) {
        User user = requireUser(actor.userId());
        if (!user.isActive()) {
            throw new AccountSuspendedException();
        }
        return user;
    }

    public PageSlice<User> listUsers(
            AuthenticatedActor actor, UserFilter filter, PageRequest pageRequest) {
        requireAdmin(actor);
        return deps.userRepository().findAll(filter, pageRequest);
    }

    public User updateUserRole(
            RoleUpdateCommand command, AuthenticatedActor actor, RequestContext context) {
        requireAdmin(actor);
        validateRoleChange(command, actor);
        Instant now = deps.clockPort().now();
        User existing = requireUser(command.targetUserId());
        User saved = deps.userRepository().save(existing.withRole(command.newRole(), now));
        String metadata = roleChangeMetadata(existing.role(), saved.role());
        Target target = new Target("USER", Long.toString(saved.id()), metadata);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.USER_ROLE_UPDATED, context, now);
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
        return saved;
    }

    public User updateUserStatus(
            StatusUpdateCommand command, AuthenticatedActor actor, RequestContext context) {
        requireAdmin(actor);
        validateStatusChange(command, actor);
        Instant now = deps.clockPort().now();
        User existing = requireUser(command.targetUserId());
        User saved = deps.userRepository().save(existing.withStatus(command.newStatus(), now));
        if (saved.status() == UserStatus.SUSPENDED) {
            deps.refreshTokenPort().revokeAllActiveByUserId(saved.id(), now);
        }
        String metadata = statusChangeMetadata(existing.status(), saved.status());
        Target target = new Target("USER", Long.toString(saved.id()), metadata);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.USER_STATUS_UPDATED, context, now);
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
        return saved;
    }

    public PageSlice<AuditEvent> listAuditLogs(AuthenticatedActor actor, PageRequest pageRequest) {
        requireAdmin(actor);
        return deps.auditLogPort().findLatest(pageRequest);
    }

    private void requireAdmin(AuthenticatedActor actor) {
        if (!actor.isAdmin()) {
            throw new AccessDeniedDomainException("Administrator privileges required");
        }
    }

    private User requireUser(long userId) {
        return deps.userRepository()
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private void validateRoleChange(RoleUpdateCommand command, AuthenticatedActor actor) {
        if (command.newRole() == UserRole.GUEST) {
            throw new DomainValidationException(
                    "INVALID_ROLE", "Cannot assign GUEST role to a registered user");
        }
        if (command.targetUserId() == actor.userId()) {
            throw new DomainValidationException(
                    "SELF_ROLE_CHANGE_FORBIDDEN", "You cannot change your own role");
        }
    }

    private void validateStatusChange(StatusUpdateCommand command, AuthenticatedActor actor) {
        if (command.targetUserId() == actor.userId()
                && command.newStatus() == UserStatus.SUSPENDED) {
            throw new DomainValidationException(
                    "SELF_SUSPENSION_FORBIDDEN", "Administrators cannot suspend themselves");
        }
    }

    private String roleChangeMetadata(UserRole from, UserRole to) {
        return "{\"from\":\"" + from.name() + "\",\"to\":\"" + to.name() + "\"}";
    }

    private String statusChangeMetadata(UserStatus from, UserStatus to) {
        return "{\"from\":\"" + from.name() + "\",\"to\":\"" + to.name() + "\"}";
    }
}
