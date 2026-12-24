package com.codearena.backend.persistence;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProblemJpaRepository
        extends JpaRepository<ProblemJpaEntity, Long>, JpaSpecificationExecutor<ProblemJpaEntity> {

    @Override
    @EntityGraph(attributePaths = "topics")
    Optional<ProblemJpaEntity> findById(Long id);

    @EntityGraph(attributePaths = "topics")
    Optional<ProblemJpaEntity> findBySlugIgnoreCase(String slug);

    boolean existsBySlugIgnoreCase(String slug);

    @Override
    @EntityGraph(attributePaths = "topics")
    Page<ProblemJpaEntity> findAll(Specification<ProblemJpaEntity> spec, Pageable pageable);
}
