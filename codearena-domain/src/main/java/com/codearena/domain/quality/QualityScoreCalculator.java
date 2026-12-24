package com.codearena.domain.quality;

import java.util.List;
import java.util.Map;

public class QualityScoreCalculator {

    public static final int MAX_SCORE = 100;
    public static final int MIN_SCORE = 0;

    public int calculate(
            List<QualityFinding> findings, Map<String, QualityRuleConfig> rulesByCode) {
        int totalPenalty = 0;
        for (QualityFinding finding : findings) {
            QualityRuleConfig rule = rulesByCode.get(finding.ruleCode());
            if (rule != null) {
                totalPenalty += Math.max(0, rule.penaltyPoints());
            }
        }
        return Math.max(MIN_SCORE, MAX_SCORE - totalPenalty);
    }
}
