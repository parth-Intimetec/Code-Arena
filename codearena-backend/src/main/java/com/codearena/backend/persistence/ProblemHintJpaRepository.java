package com.codearena.backend.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProblemHintJpaRepository extends JpaRepository<ProblemHintJpaEntity, Long> {

    Optional<ProblemHintJpaEntity> findByProblemIdAndHintLevel(long problemId, byte hintLevel);

    List<ProblemHintJpaEntity> findByProblemIdOrderByHintLevelAsc(long problemId);
}
