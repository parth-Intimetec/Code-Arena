package com.codearena.backend.persistence;

import com.codearena.domain.port.ProblemHintRepositoryPort;
import com.codearena.domain.problem.ProblemHint;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaProblemHintRepositoryAdapter implements ProblemHintRepositoryPort {

    private final ProblemHintJpaRepository repository;

    public JpaProblemHintRepositoryAdapter(ProblemHintJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public ProblemHint upsert(ProblemHint hint) {
        ProblemHintJpaEntity entity =
                repository
                        .findByProblemIdAndHintLevel(hint.problemId(), (byte) hint.hintLevel())
                        .orElseGet(() ->
                                ProblemHintJpaEntity.create(
                                        hint.problemId(), hint.hintLevel(), hint.contentMd()));
        entity.updateContent(hint.contentMd());
        return repository.save(entity).toDomain();
    }

    @Override
    public List<ProblemHint> findByProblemIdOrderByHintLevel(long problemId) {
        return repository.findByProblemIdOrderByHintLevelAsc(problemId).stream()
                .map(ProblemHintJpaEntity::toDomain)
                .toList();
    }
}
