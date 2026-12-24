package com.codearena.backend.persistence;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenJpaEntity, Long> {

    Optional<RefreshTokenJpaEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query(
            "UPDATE RefreshTokenJpaEntity t SET t.revokedAt = :revokedAt WHERE t.id = :id AND t.revokedAt IS NULL")
    void revokeById(@Param("id") long id, @Param("revokedAt") Instant revokedAt);

    @Modifying
    @Query(
            "UPDATE RefreshTokenJpaEntity t SET t.revokedAt = :revokedAt "
                    + "WHERE t.userId = :userId AND t.revokedAt IS NULL")
    void revokeAllActiveByUserId(
            @Param("userId") long userId, @Param("revokedAt") Instant revokedAt);
}
