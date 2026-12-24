package com.codearena.backend.persistence;

import com.codearena.domain.identity.RefreshToken;
import com.codearena.domain.port.RefreshTokenPort;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaRefreshTokenAdapter implements RefreshTokenPort {

    private final RefreshTokenJpaRepository repository;

    public JpaRefreshTokenAdapter(RefreshTokenJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public RefreshToken save(RefreshToken token) {
        return repository.save(RefreshTokenJpaEntity.fromDomain(token)).toDomain();
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(RefreshTokenJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public void revokeById(long id, Instant revokedAt) {
        repository.revokeById(id, revokedAt);
    }

    @Override
    @Transactional
    public void revokeAllActiveByUserId(long userId, Instant revokedAt) {
        repository.revokeAllActiveByUserId(userId, revokedAt);
    }
}
