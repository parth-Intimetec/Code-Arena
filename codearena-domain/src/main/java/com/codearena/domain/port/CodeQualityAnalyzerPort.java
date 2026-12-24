package com.codearena.domain.port;

import com.codearena.domain.quality.CodeQualityReport;
import com.codearena.domain.quality.QualityRuleConfig;
import java.util.List;

public interface CodeQualityAnalyzerPort {

    CodeQualityReport analyze(String sourceCode, List<QualityRuleConfig> activeRules);
}
