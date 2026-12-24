package com.codearena.backend.persistence;

import com.codearena.contracts.identity.UserStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface UserJpaRepository
        extends JpaRepository<UserJpaEntity, Long>, JpaSpecificationExecutor<UserJpaEntity> {

    Optional<UserJpaEntity> findByUsernameIgnoreCase(String username);

    Optional<UserJpaEntity> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserJpaEntity u WHERE u.id = :userId")
    Optional<UserJpaEntity> findByIdForUpdate(@Param("userId") long userId);

    Page<UserJpaEntity> findByStatusOrderByRatingDescIdAsc(UserStatus status, Pageable pageable);

    @Query(
            "SELECT COUNT(u) FROM UserJpaEntity u WHERE u.status = :status"
                    + " AND (u.rating > :rating OR (u.rating = :rating AND u.id < :userId))")
    long countHigherRanked(
            @Param("status") UserStatus status,
            @Param("rating") int rating,
            @Param("userId") long userId);
}
