package com.codearena.backend.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SubmissionQualityFindingJpaRepository
        extends JpaRepository<SubmissionQualityFindingJpaEntity, Long> {

    void deleteBySubmissionId(long submissionId);

    List<SubmissionQualityFindingJpaEntity> findBySubmissionIdOrderByLineNumberAscIdAsc(
            long submissionId);
}
