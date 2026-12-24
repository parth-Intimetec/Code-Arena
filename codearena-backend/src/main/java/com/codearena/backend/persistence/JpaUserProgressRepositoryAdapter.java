package com.codearena.backend.persistence;

import com.codearena.domain.learning.UserProblemProgress;
import com.codearena.domain.port.UserProgressRepositoryPort;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaUserProgressRepositoryAdapter implements UserProgressRepositoryPort {

    private final UserProblemProgressJpaRepository repository;

    public JpaUserProgressRepositoryAdapter(UserProblemProgressJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserProblemProgress> findByUserIdAndProblemId(long userId, long problemId) {
        return repository
                .findById(new UserProblemProgressId(userId, problemId))
                .map(UserProblemProgressJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public UserProblemProgress save(UserProblemProgress progress) {
        return repository.save(UserProblemProgressJpaEntity.fromDomain(progress)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserProblemProgress> findByUserId(long userId) {
        return repository.findByIdUserId(userId).stream()
                .map(UserProblemProgressJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int countSolvedByUserId(long userId) {
        return repository.countByIdUserIdAndFirstAcceptedAtIsNotNull(userId);
    }
}
