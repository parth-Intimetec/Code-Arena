package com.codearena.backend.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface SubmissionJpaRepository extends JpaRepository<SubmissionJpaEntity, Long> {

    Page<SubmissionJpaEntity> findByUserIdOrderByCreatedAtDescIdDesc(
            long userId, Pageable pageable);
}
