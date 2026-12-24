package com.codearena.analysis;

import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.github.javaparser.ast.CompilationUnit;
import java.util.List;

public interface JavaQualityRule {

    String ruleCode();

    List<QualityFinding> evaluate(CompilationUnit unit, QualityRuleConfig config);
}
