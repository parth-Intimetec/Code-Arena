package com.codearena.domain.identity;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.audit.AuditEvent.AuditRecordContext;
import com.codearena.domain.audit.AuditEvent.Target;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AccountSuspendedException;
import com.codearena.domain.exception.DuplicateUserException;
import com.codearena.domain.exception.InvalidCredentialsException;
import com.codearena.domain.exception.InvalidTokenException;
import java.time.Instant;
import java.util.Optional;

public class AuthService {

    private final AuthDependencies deps;

    public AuthService(AuthDependencies deps) {
        this.deps = deps;
    }

    public User register(RegisterUserCommand command, RequestContext context) {
        String username = deps.validationPolicy().normalizeUsername(command.username());
        String email = deps.validationPolicy().normalizeEmail(command.email());
        deps.validationPolicy().validatePasswordStrength(command.password());
        ensureUniqueIdentity(username, email);

        Instant now = deps.clockPort().now();
        User candidate =
                newLearner(
                        new NormalizedIdentity(username, email),
                        deps.passwordHasher().hash(command.password()));
        User saved = deps.userRepository().save(candidate);
        recordUserAudit(
                saved,
                new Target("USER", Long.toString(saved.id()), "{\"role\":\"LEARNER\"}"),
                new AuditRecordContext(AuditAction.USER_REGISTERED, context, now));
        return saved;
    }

    public AuthSession login(LoginCommand command, RequestContext context) {
        String identifier = command.identifier().trim();
        Optional<User> candidate = findByIdentifier(identifier);
        if (candidate.isEmpty() || !passwordMatches(command.password(), candidate.get())) {
            recordFailedLogin(identifier, context);
            throw new InvalidCredentialsException();
        }
        User user = requireActive(candidate.get());
        AuthSession session = issueSession(user);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.USER_LOGGED_IN, context, deps.clockPort().now());
        recordUserAudit(user, new Target("USER", Long.toString(user.id()), "{}"), auditContext);
        return session;
    }

    public AuthSession refresh(String rawRefreshToken, RequestContext context) {
        Instant now = deps.clockPort().now();
        String hash = deps.tokenProvider().hashRefreshToken(rawRefreshToken);
        RefreshToken existing =
                deps.refreshTokenPort()
                        .findByTokenHash(hash)
                        .orElseThrow(
                                () -> new InvalidTokenException("Refresh token not recognized"));
        if (existing.isRevoked()) {
            handleTokenReuse(existing, now, context);
        }
        if (existing.isExpired(now)) {
            throw new InvalidTokenException("Refresh token has expired");
        }
        return rotateSession(existing, now, context);
    }

    public void logout(String rawRefreshToken, AuthenticatedActor actor, RequestContext context) {
        Instant now = deps.clockPort().now();
        String hash = deps.tokenProvider().hashRefreshToken(rawRefreshToken);
        Optional<RefreshToken> existing = deps.refreshTokenPort().findByTokenHash(hash);
        if (existing.isEmpty()) {
            return;
        }
        RefreshToken token = existing.get();
        enforceLogoutOwnership(token, actor);
        if (!token.isRevoked()) {
            deps.refreshTokenPort().revokeById(token.id(), now);
        }
        recordActorAudit(
                actor,
                new Target("USER", Long.toString(token.userId()), "{}"),
                new AuditRecordContext(AuditAction.USER_LOGGED_OUT, context, now));
    }

    private void ensureUniqueIdentity(String username, String email) {
        if (deps.userRepository().existsByUsernameIgnoreCase(username)) {
            throw new DuplicateUserException("Username is already registered");
        }
        if (deps.userRepository().existsByEmailIgnoreCase(email)) {
            throw new DuplicateUserException("Email is already registered");
        }
    }

    private User newLearner(NormalizedIdentity identity, String hash) {
        Instant now = deps.clockPort().now();
        return new User(
                0L,
                identity.username(),
                identity.email(),
                hash,
                UserRole.LEARNER,
                UserStatus.ACTIVE,
                User.DEFAULT_RATING,
                now,
                now);
    }

    private Optional<User> findByIdentifier(String identifier) {
        if (identifier.contains("@")) {
            return deps.userRepository().findByEmailIgnoreCase(identifier);
        }
        return deps.userRepository().findByUsernameIgnoreCase(identifier);
    }

    private boolean passwordMatches(String rawPassword, User user) {
        return deps.passwordHasher().matches(rawPassword, user.passwordHash());
    }

    private User requireActive(User user) {
        if (!user.isActive()) {
            throw new AccountSuspendedException();
        }
        return user;
    }

    private AuthSession issueSession(User user) {
        Instant now = deps.clockPort().now();
        String accessToken = deps.tokenProvider().issueAccessToken(user, now);
        String rawRefresh = deps.tokenProvider().generateRefreshToken();
        String refreshHash = deps.tokenProvider().hashRefreshToken(rawRefresh);
        Instant expiresAt = now.plusSeconds(deps.tokenProvider().refreshTokenTtlSeconds());
        deps.refreshTokenPort()
                .save(
                        new RefreshToken(
                                0L, user.id(), refreshHash, expiresAt, Optional.empty(), now));
        return new AuthSession(
                accessToken, rawRefresh, deps.tokenProvider().accessTokenTtlSeconds(), user);
    }

    private AuthSession rotateSession(RefreshToken existing, Instant now, RequestContext context) {
        User user =
                deps.userRepository()
                        .findById(existing.userId())
                        .orElseThrow(
                                () -> new InvalidTokenException("Token owner no longer exists"));
        requireActive(user);
        deps.refreshTokenPort().revokeById(existing.id(), now);
        AuthSession session = issueSession(user);
        recordUserAudit(
                user,
                new Target("USER", Long.toString(user.id()), "{}"),
                new AuditRecordContext(AuditAction.TOKEN_REFRESHED, context, now));
        return session;
    }

    private void handleTokenReuse(RefreshToken token, Instant now, RequestContext context) {
        deps.refreshTokenPort().revokeAllActiveByUserId(token.userId(), now);
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.TOKEN_REUSE_DETECTED, context, now);
        Target target = new Target("USER", Long.toString(token.userId()), "{\"revokedAll\":true}");
        deps.auditLogPort().record(AuditEvent.anonymous(target, auditContext));
        throw new InvalidTokenException("Refresh token reuse detected; active sessions revoked");
    }

    private void enforceLogoutOwnership(RefreshToken token, AuthenticatedActor actor) {
        if (!actor.isAdmin() && token.userId() != actor.userId()) {
            throw new AccessDeniedDomainException("Cannot revoke another user's refresh token");
        }
    }

    private void recordFailedLogin(String identifier, RequestContext context) {
        String safeIdentifier =
                identifier.replace("\\", "").replace("\"", "").replace("\r", "").replace("\n", "");
        if (safeIdentifier.length() > 120) {
            safeIdentifier = safeIdentifier.substring(0, 120);
        }
        String metadata = "{\"identifier\":\"" + safeIdentifier + "\"}";
        AuditRecordContext auditContext =
                new AuditRecordContext(AuditAction.LOGIN_FAILED, context, deps.clockPort().now());
        deps.auditLogPort()
                .record(AuditEvent.anonymous(new Target("AUTH", "login", metadata), auditContext));
    }

    private void recordUserAudit(User user, Target target, AuditRecordContext auditContext) {
        AuthenticatedActor actor = new AuthenticatedActor(user.id(), user.username(), user.role());
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
    }

    private void recordActorAudit(
            AuthenticatedActor actor, Target target, AuditRecordContext auditContext) {
        deps.auditLogPort().record(AuditEvent.forActor(actor, target, auditContext));
    }

    private record NormalizedIdentity(String username, String email) {}
}
