package com.codearena.backend.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserTopicStatsJpaRepository
        extends JpaRepository<UserTopicStatsJpaEntity, UserTopicStatsId> {

    List<UserTopicStatsJpaEntity> findByIdUserIdOrderByRecentFailureStreakDescIdTopicIdAsc(
            long userId);
}
