package com.codearena.domain.identity;

import com.codearena.domain.audit.AuditEvent;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.exception.InvalidTokenException;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.PasswordHasherPort;
import com.codearena.domain.port.RefreshTokenPort;
import com.codearena.domain.port.TokenProviderPort;
import com.codearena.domain.port.UserRepositoryPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

final class IdentityTestFakes {

    private IdentityTestFakes() {}

    static final class MutableClock implements ClockPort {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        @Override
        public Instant now() {
            return current;
        }

        void advanceSeconds(long seconds) {
            current = current.plusSeconds(seconds);
        }
    }

    static final class InMemoryUserRepository implements UserRepositoryPort {
        private final Map<Long, User> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public User save(User user) {
            long id = user.id() > 0 ? user.id() : seq.getAndIncrement();
            User saved =
                    new User(
                            id,
                            user.username(),
                            user.email(),
                            user.passwordHash(),
                            user.role(),
                            user.status(),
                            user.rating(),
                            user.createdAt(),
                            user.updatedAt());
            store.put(id, saved);
            return saved;
        }

        @Override
        public Optional<User> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public Optional<User> findByUsernameIgnoreCase(String username) {
            return store.values().stream()
                    .filter(u -> u.username().equalsIgnoreCase(username))
                    .findFirst();
        }

        @Override
        public Optional<User> findByEmailIgnoreCase(String email) {
            return store.values().stream()
                    .filter(u -> u.email().equalsIgnoreCase(email))
                    .findFirst();
        }

        @Override
        public boolean existsByUsernameIgnoreCase(String username) {
            return findByUsernameIgnoreCase(username).isPresent();
        }

        @Override
        public boolean existsByEmailIgnoreCase(String email) {
            return findByEmailIgnoreCase(email).isPresent();
        }

        @Override
        public PageSlice<User> findAll(UserFilter filter, PageRequest pageRequest) {
            List<User> sorted =
                    store.values().stream()
                            .filter(u -> matchesFilter(u, filter))
                            .sorted(Comparator.comparingLong(User::id))
                            .toList();
            return slice(sorted, pageRequest);
        }

        private boolean matchesFilter(User user, UserFilter filter) {
            boolean roleMatches = filter.role().map(r -> user.role() == r).orElse(true);
            boolean searchMatches =
                    filter.searchQuery()
                            .map(q -> q.trim().toLowerCase(java.util.Locale.ROOT))
                            .filter(q -> !q.isEmpty())
                            .map(q ->
                                    user.username().toLowerCase(java.util.Locale.ROOT).contains(q)
                                            || user.email()
                                                    .toLowerCase(java.util.Locale.ROOT)
                                                    .contains(q))
                            .orElse(true);
            return roleMatches && searchMatches;
        }
    }

    static final class InMemoryRefreshTokenStore implements RefreshTokenPort {
        private final Map<Long, RefreshToken> store = new HashMap<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public RefreshToken save(RefreshToken token) {
            long id = token.id() > 0 ? token.id() : seq.getAndIncrement();
            RefreshToken saved =
                    new RefreshToken(
                            id,
                            token.userId(),
                            token.tokenHash(),
                            token.expiresAt(),
                            token.revokedAt(),
                            token.createdAt());
            store.put(id, saved);
            return saved;
        }

        @Override
        public Optional<RefreshToken> findByTokenHash(String tokenHash) {
            return store.values().stream().filter(t -> t.tokenHash().equals(tokenHash)).findFirst();
        }

        @Override
        public void revokeById(long id, Instant revokedAt) {
            RefreshToken existing = store.get(id);
            if (existing != null && !existing.isRevoked()) {
                store.put(id, revokeCopy(existing, revokedAt));
            }
        }

        @Override
        public void revokeAllActiveByUserId(long userId, Instant revokedAt) {
            List<Long> ids =
                    store.values().stream()
                            .filter(t -> t.userId() == userId && !t.isRevoked())
                            .map(RefreshToken::id)
                            .toList();
            ids.forEach(id -> revokeById(id, revokedAt));
        }

        private RefreshToken revokeCopy(RefreshToken token, Instant revokedAt) {
            return new RefreshToken(
                    token.id(),
                    token.userId(),
                    token.tokenHash(),
                    token.expiresAt(),
                    Optional.of(revokedAt),
                    token.createdAt());
        }
    }

    static final class InMemoryAuditLog implements AuditLogPort {
        private final List<AuditEvent> events = new ArrayList<>();
        private final AtomicLong seq = new AtomicLong(1L);

        @Override
        public void record(AuditEvent event) {
            events.add(
                    new AuditEvent(
                            seq.getAndIncrement(),
                            event.actorUserId(),
                            event.actorRole(),
                            event.action(),
                            event.resourceType(),
                            event.resourceId(),
                            event.metadataJson(),
                            event.ipAddress(),
                            event.createdAt()));
        }

        @Override
        public PageSlice<AuditEvent> findLatest(PageRequest pageRequest) {
            List<AuditEvent> reversed =
                    events.stream()
                            .sorted(Comparator.comparingLong(AuditEvent::id).reversed())
                            .toList();
            return slice(reversed, pageRequest);
        }

        List<AuditEvent> all() {
            return List.copyOf(events);
        }
    }

    static final class FakePasswordHasher implements PasswordHasherPort {
        @Override
        public String hash(String rawPassword) {
            return "hashed:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String passwordHash) {
            return hash(rawPassword).equals(passwordHash);
        }
    }

    static final class FakeTokenProvider implements TokenProviderPort {
        private final AtomicInteger counter = new AtomicInteger(1);

        @Override
        public String issueAccessToken(User user, Instant now) {
            return "jwt-" + user.id() + "-" + user.role().name() + "-" + counter.getAndIncrement();
        }

        @Override
        public TokenClaims parseAccessToken(String token) {
            throw new InvalidTokenException("Not implemented in fake");
        }

        @Override
        public long accessTokenTtlSeconds() {
            return 900L;
        }

        @Override
        public String generateRefreshToken() {
            return "refresh-" + counter.getAndIncrement();
        }

        @Override
        public String hashRefreshToken(String rawRefreshToken) {
            return "sha256:" + rawRefreshToken;
        }

        @Override
        public long refreshTokenTtlSeconds() {
            return 604_800L;
        }
    }

    private static <T> PageSlice<T> slice(List<T> all, PageRequest pageRequest) {
        int from = Math.min(pageRequest.page() * pageRequest.size(), all.size());
        int to = Math.min(from + pageRequest.size(), all.size());
        int totalPages = (int) Math.ceil((double) all.size() / pageRequest.size());
        return new PageSlice<>(
                all.subList(from, to),
                pageRequest.page(),
                pageRequest.size(),
                all.size(),
                totalPages);
    }
}
