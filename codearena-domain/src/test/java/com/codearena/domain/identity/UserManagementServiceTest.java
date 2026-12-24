package com.codearena.domain.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.DomainValidationException;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryAuditLog;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryRefreshTokenStore;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryUserRepository;
import com.codearena.domain.identity.IdentityTestFakes.MutableClock;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");
    private static final RequestContext CTX = new RequestContext("127.0.0.1");

    private InMemoryUserRepository users;
    private InMemoryRefreshTokenStore tokens;
    private InMemoryAuditLog auditLog;
    private UserManagementService service;
    private User admin;
    private User learner;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        tokens = new InMemoryRefreshTokenStore();
        auditLog = new InMemoryAuditLog();
        UserManagementDependencies deps =
                new UserManagementDependencies(users, tokens, auditLog, new MutableClock(NOW));
        service = new UserManagementService(deps);
        admin = saveUser("admin", "admin@codearena.local", UserRole.ADMIN);
        learner = saveUser("learner", "learner@example.com", UserRole.LEARNER);
    }

    private User saveUser(String username, String email, UserRole role) {
        return users.save(
                new User(0L, username, email, "hash", role, UserStatus.ACTIVE, 1200, NOW, NOW));
    }

    @Test
    void returnsOwnProfileForActiveUser() {
        // Given
        AuthenticatedActor actor =
                new AuthenticatedActor(learner.id(), learner.username(), learner.role());

        // When
        User profile = service.getOwnProfile(actor);

        // Then
        assertThat(profile.username()).isEqualTo("learner");
    }

    @Test
    void deniesAdminEndpointsToNonAdmins() {
        // Given
        AuthenticatedActor actor =
                new AuthenticatedActor(learner.id(), learner.username(), learner.role());
        AuthenticatedActor authorActor =
                new AuthenticatedActor(99L, "author", UserRole.PROBLEM_AUTHOR);

        // When / Then
        assertThatThrownBy(
                        () -> service.listUsers(actor, UserFilter.empty(), new PageRequest(0, 10)))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() ->
                        service.listUsers(authorActor, UserFilter.empty(), new PageRequest(0, 10)))
                .isInstanceOf(AccessDeniedDomainException.class);
        assertThatThrownBy(() -> service.listAuditLogs(actor, new PageRequest(0, 10)))
                .isInstanceOf(AccessDeniedDomainException.class);
    }

    @Test
    void listsAndFiltersUsersBySearchAndRoleForAdmin() {
        saveUser("alice_dev", "alice@company.org", UserRole.PROBLEM_AUTHOR);
        AuthenticatedActor adminActor =
                new AuthenticatedActor(admin.id(), admin.username(), admin.role());

        var byEmail =
                service.listUsers(
                        adminActor,
                        new UserFilter(Optional.of("COMPANY.ORG"), Optional.empty()),
                        new PageRequest(0, 10));
        var byRole =
                service.listUsers(
                        adminActor,
                        new UserFilter(Optional.empty(), Optional.of(UserRole.LEARNER)),
                        new PageRequest(0, 10));

        assertThat(byEmail.items()).extracting(User::username).containsExactly("alice_dev");
        assertThat(byRole.items()).extracting(User::username).containsExactly("learner");
    }

    @Test
    void promotesLearnerToProblemAuthorAndAuditsChange() {
        // Given
        AuthenticatedActor adminActor =
                new AuthenticatedActor(admin.id(), admin.username(), admin.role());

        // When
        User updated =
                service.updateUserRole(
                        new RoleUpdateCommand(learner.id(), UserRole.PROBLEM_AUTHOR),
                        adminActor,
                        CTX);

        // Then
        assertThat(updated.role()).isEqualTo(UserRole.PROBLEM_AUTHOR);
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .containsExactly(AuditAction.USER_ROLE_UPDATED);
    }

    @Test
    void forbidsAssigningGuestRoleAndSelfDemotion() {
        // Given
        AuthenticatedActor adminActor =
                new AuthenticatedActor(admin.id(), admin.username(), admin.role());

        // When / Then
        assertThatThrownBy(() ->
                        service.updateUserRole(
                                new RoleUpdateCommand(learner.id(), UserRole.GUEST),
                                adminActor,
                                CTX))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() ->
                        service.updateUserRole(
                                new RoleUpdateCommand(admin.id(), UserRole.LEARNER),
                                adminActor,
                                CTX))
                .isInstanceOf(DomainValidationException.class)
                .hasMessage("You cannot change your own role");
    }

    @Test
    void suspendsUserAndRevokesAllActiveRefreshTokens() {
        // Given
        AuthenticatedActor adminActor =
                new AuthenticatedActor(admin.id(), admin.username(), admin.role());
        RefreshToken token =
                tokens.save(
                        new RefreshToken(
                                0L,
                                learner.id(),
                                "hash1",
                                NOW.plusSeconds(3600),
                                Optional.empty(),
                                NOW));

        // When
        User suspended =
                service.updateUserStatus(
                        new StatusUpdateCommand(learner.id(), UserStatus.SUSPENDED),
                        adminActor,
                        CTX);

        // Then
        assertThat(suspended.status()).isEqualTo(UserStatus.SUSPENDED);
        assertThat(tokens.findByTokenHash(token.tokenHash()).orElseThrow().isRevoked()).isTrue();
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .containsExactly(AuditAction.USER_STATUS_UPDATED);
    }

    @Test
    void forbidsSelfSuspension() {
        // Given
        AuthenticatedActor adminActor =
                new AuthenticatedActor(admin.id(), admin.username(), admin.role());

        // When / Then
        assertThatThrownBy(() ->
                        service.updateUserStatus(
                                new StatusUpdateCommand(admin.id(), UserStatus.SUSPENDED),
                                adminActor,
                                CTX))
                .isInstanceOf(DomainValidationException.class);
    }
}
