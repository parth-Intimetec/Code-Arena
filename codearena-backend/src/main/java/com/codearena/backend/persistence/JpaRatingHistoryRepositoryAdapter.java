package com.codearena.backend.persistence;

import com.codearena.domain.learning.RatingHistoryEntry;
import com.codearena.domain.port.RatingHistoryRepositoryPort;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaRatingHistoryRepositoryAdapter implements RatingHistoryRepositoryPort {

    private final RatingHistoryJpaRepository repository;

    public JpaRatingHistoryRepositoryAdapter(RatingHistoryJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public RatingHistoryEntry save(RatingHistoryEntry entry) {
        return repository.save(RatingHistoryJpaEntity.fromDomain(entry)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsBySubmissionId(long submissionId) {
        return repository.existsBySubmissionId(submissionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RatingHistoryEntry> findByUserIdOrderByCreatedAtDesc(long userId) {
        return repository.findByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(RatingHistoryJpaEntity::toDomain)
                .toList();
    }
}
