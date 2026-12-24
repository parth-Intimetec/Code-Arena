package com.codearena.domain.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codearena.contracts.audit.AuditAction;
import com.codearena.contracts.identity.UserRole;
import com.codearena.contracts.identity.UserStatus;
import com.codearena.domain.common.RequestContext;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AccountSuspendedException;
import com.codearena.domain.exception.DuplicateUserException;
import com.codearena.domain.exception.InvalidCredentialsException;
import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.identity.IdentityTestFakes.FakePasswordHasher;
import com.codearena.domain.identity.IdentityTestFakes.FakeTokenProvider;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryAuditLog;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryRefreshTokenStore;
import com.codearena.domain.identity.IdentityTestFakes.InMemoryUserRepository;
import com.codearena.domain.identity.IdentityTestFakes.MutableClock;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private static final Instant START = Instant.parse("2026-12-19T12:00:00Z");
    private static final RequestContext CTX = new RequestContext("127.0.0.1");

    private MutableClock clock;
    private InMemoryUserRepository users;
    private InMemoryAuditLog auditLog;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        users = new InMemoryUserRepository();
        auditLog = new InMemoryAuditLog();
        AuthDependencies deps =
                new AuthDependencies(
                        users,
                        new InMemoryRefreshTokenStore(),
                        new FakePasswordHasher(),
                        new FakeTokenProvider(),
                        auditLog,
                        clock,
                        new IdentityValidationPolicy());
        authService = new AuthService(deps);
    }

    @Test
    void registersNewUserAsActiveLearnerWithDefaultRatingAndAuditLog() {
        // Given
        RegisterUserCommand command =
                new RegisterUserCommand("alice_01", "Alice@Example.com", "StrongPass1");

        // When
        User registered = authService.register(command, CTX);

        // Then
        assertThat(registered.role()).isEqualTo(UserRole.LEARNER);
        assertThat(registered.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(registered.rating()).isEqualTo(1200);
        assertThat(registered.email()).isEqualTo("alice@example.com");
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .containsExactly(AuditAction.USER_REGISTERED);
    }

    @Test
    void rejectsDuplicateUsernameAndEmail() {
        // Given
        authService.register(
                new RegisterUserCommand("bob_dev", "bob@example.com", "StrongPass1"), CTX);

        // When / Then
        assertThatThrownBy(() ->
                        authService.register(
                                new RegisterUserCommand(
                                        "BOB_DEV", "other@example.com", "StrongPass1"),
                                CTX))
                .isInstanceOf(DuplicateUserException.class);
        assertThatThrownBy(() ->
                        authService.register(
                                new RegisterUserCommand(
                                        "other_user", "BOB@example.com", "StrongPass1"),
                                CTX))
                .isInstanceOf(DuplicateUserException.class);
    }

    @Test
    void logsInByUsernameAndEmailAndAuditsFailure() {
        // Given
        authService.register(
                new RegisterUserCommand("carol", "carol@example.com", "StrongPass1"), CTX);

        // When
        AuthSession byUsername = authService.login(new LoginCommand("carol", "StrongPass1"), CTX);
        AuthSession byEmail =
                authService.login(new LoginCommand("CAROL@example.com", "StrongPass1"), CTX);

        // Then
        assertThat(byUsername.accessToken()).isNotBlank();
        assertThat(byEmail.refreshToken()).isNotBlank();
        assertThatThrownBy(() -> authService.login(new LoginCommand("carol", "WrongPass1"), CTX))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(auditLog.all()).extracting(e -> e.action()).contains(AuditAction.LOGIN_FAILED);
    }

    @Test
    void rejectsSuspendedUserOnLogin() {
        // Given
        User user =
                authService.register(
                        new RegisterUserCommand("dave", "dave@example.com", "StrongPass1"), CTX);
        users.save(user.withStatus(UserStatus.SUSPENDED, START));

        // When / Then
        assertThatThrownBy(() -> authService.login(new LoginCommand("dave", "StrongPass1"), CTX))
                .isInstanceOf(AccountSuspendedException.class);
    }

    @Test
    void rotatesRefreshTokenAndRevokesAllSessionsOnReuseDetection() {
        // Given
        authService.register(
                new RegisterUserCommand("erin", "erin@example.com", "StrongPass1"), CTX);
        AuthSession initial = authService.login(new LoginCommand("erin", "StrongPass1"), CTX);

        // When
        AuthSession rotated = authService.refresh(initial.refreshToken(), CTX);

        // Then
        assertThat(rotated.refreshToken()).isNotEqualTo(initial.refreshToken());
        assertThatThrownBy(() -> authService.refresh(initial.refreshToken(), CTX))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("reuse");
        assertThatThrownBy(() -> authService.refresh(rotated.refreshToken(), CTX))
                .isInstanceOf(InvalidTokenException.class);
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .contains(AuditAction.TOKEN_REFRESHED, AuditAction.TOKEN_REUSE_DETECTED);
    }

    @Test
    void rejectsExpiredRefreshToken() {
        // Given
        authService.register(
                new RegisterUserCommand("frank", "frank@example.com", "StrongPass1"), CTX);
        AuthSession session = authService.login(new LoginCommand("frank", "StrongPass1"), CTX);
        clock.advanceSeconds(604_801L);

        // When / Then
        assertThatThrownBy(() -> authService.refresh(session.refreshToken(), CTX))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void blocksLogoutOfAnotherUsersToken() {
        // Given
        User alice =
                authService.register(
                        new RegisterUserCommand("alice", "alice@example.com", "StrongPass1"), CTX);
        User bob =
                authService.register(
                        new RegisterUserCommand("bob", "bob@example.com", "StrongPass1"), CTX);
        AuthSession aliceSession = authService.login(new LoginCommand("alice", "StrongPass1"), CTX);
        AuthenticatedActor bobActor = new AuthenticatedActor(bob.id(), bob.username(), bob.role());

        // When / Then
        assertThatThrownBy(() -> authService.logout(aliceSession.refreshToken(), bobActor, CTX))
                .isInstanceOf(AccessDeniedDomainException.class);
        AuthenticatedActor aliceActor =
                new AuthenticatedActor(alice.id(), alice.username(), alice.role());
        authService.logout(aliceSession.refreshToken(), aliceActor, CTX);
        assertThat(auditLog.all())
                .extracting(e -> e.action())
                .contains(AuditAction.USER_LOGGED_OUT);
    }
}
