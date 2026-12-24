package com.codearena.backend.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserProblemProgressJpaRepository
        extends JpaRepository<UserProblemProgressJpaEntity, UserProblemProgressId> {

    List<UserProblemProgressJpaEntity> findByIdUserId(long userId);

    int countByIdUserIdAndFirstAcceptedAtIsNotNull(long userId);
}
