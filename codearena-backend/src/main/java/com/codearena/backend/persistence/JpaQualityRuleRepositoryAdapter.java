package com.codearena.backend.persistence;

import com.codearena.domain.port.QualityRuleRepositoryPort;
import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaQualityRuleRepositoryAdapter implements QualityRuleRepositoryPort {

    private final QualityRuleJpaRepository repository;

    public JpaQualityRuleRepositoryAdapter(QualityRuleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityRuleConfig> findAllOrderByRuleCode() {
        return repository.findAllByOrderByRuleCodeAsc().stream()
                .map(QualityRuleJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityRuleConfig> findAllEnabledOrderByRuleCode() {
        return repository.findAllByEnabledTrueOrderByRuleCodeAsc().stream()
                .map(QualityRuleJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QualityRuleConfig> findByRuleCodeIgnoreCase(String ruleCode) {
        return repository.findByRuleCodeIgnoreCase(ruleCode).map(QualityRuleJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public QualityRuleConfig save(QualityRuleConfig rule) {
        return repository.save(QualityRuleJpaEntity.fromDomain(rule)).toDomain();
    }
}
