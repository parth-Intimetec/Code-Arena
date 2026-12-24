package com.codearena.backend.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface RatingHistoryJpaRepository extends JpaRepository<RatingHistoryJpaEntity, Long> {

    boolean existsBySubmissionId(long submissionId);

    List<RatingHistoryJpaEntity> findByUserIdOrderByCreatedAtDescIdDesc(long userId);
}
