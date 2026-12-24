package com.codearena.backend.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SubmissionTestResultJpaRepository
        extends JpaRepository<SubmissionTestResultJpaEntity, Long> {

    List<SubmissionTestResultJpaEntity> findBySubmissionIdOrderByIdAsc(long submissionId);
}
