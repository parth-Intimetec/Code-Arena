package com.codearena.backend.persistence;

import com.codearena.domain.learning.UserTopicStats;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaUserTopicStatsRepositoryAdapter implements UserTopicStatsRepositoryPort {

    private final UserTopicStatsJpaRepository repository;

    public JpaUserTopicStatsRepositoryAdapter(UserTopicStatsJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserTopicStats> findByUserIdAndTopicId(long userId, long topicId) {
        return repository
                .findById(new UserTopicStatsId(userId, topicId))
                .map(UserTopicStatsJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public UserTopicStats save(UserTopicStats stats) {
        return repository.save(UserTopicStatsJpaEntity.fromDomain(stats)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserTopicStats> findByUserIdOrderByStreakDesc(long userId) {
        return repository.findByIdUserIdOrderByRecentFailureStreakDescIdTopicIdAsc(userId).stream()
                .map(UserTopicStatsJpaEntity::toDomain)
                .toList();
    }
}
