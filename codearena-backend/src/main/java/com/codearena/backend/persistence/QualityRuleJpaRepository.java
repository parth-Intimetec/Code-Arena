package com.codearena.backend.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface QualityRuleJpaRepository extends JpaRepository<QualityRuleJpaEntity, Long> {

    List<QualityRuleJpaEntity> findAllByOrderByRuleCodeAsc();

    List<QualityRuleJpaEntity> findAllByEnabledTrueOrderByRuleCodeAsc();

    Optional<QualityRuleJpaEntity> findByRuleCodeIgnoreCase(String ruleCode);
}
