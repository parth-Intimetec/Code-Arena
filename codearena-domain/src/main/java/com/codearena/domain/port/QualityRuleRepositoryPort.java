package com.codearena.domain.port;

import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;
import java.util.Optional;

public interface QualityRuleRepositoryPort {

    List<QualityRuleConfig> findAllOrderByRuleCode();

    List<QualityRuleConfig> findAllEnabledOrderByRuleCode();

    Optional<QualityRuleConfig> findByRuleCodeIgnoreCase(String ruleCode);

    QualityRuleConfig save(QualityRuleConfig rule);
}
