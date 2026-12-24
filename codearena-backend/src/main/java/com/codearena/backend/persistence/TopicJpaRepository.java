package com.codearena.backend.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TopicJpaRepository extends JpaRepository<TopicJpaEntity, Long> {

    Optional<TopicJpaEntity> findByCodeIgnoreCase(String code);

    List<TopicJpaEntity> findAllByCodeIn(Collection<String> codes);

    List<TopicJpaEntity> findAllByOrderByCodeAsc();

    boolean existsByCodeIgnoreCase(String code);
}
