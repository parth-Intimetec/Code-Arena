package com.codearena.backend.web;

import com.codearena.contracts.quality.QualityFindingResponse;
import com.codearena.contracts.quality.QualityRuleResponse;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.domain.quality.QualityFinding;
import com.codearena.domain.quality.QualityRuleConfig;
import com.codearena.domain.quality.SubmissionQualityReportView;
import java.util.List;

final class QualityDtoMapper {

    private QualityDtoMapper() {}

    static QualityRuleResponse toRuleResponse(QualityRuleConfig rule) {
        return new QualityRuleResponse(
                rule.ruleCode(),
                rule.category(),
                rule.description(),
                rule.severity(),
                rule.penaltyPoints(),
                rule.enabled(),
                rule.configJson(),
                rule.updatedAt());
    }

    static SubmissionQualityReportResponse toReportResponse(SubmissionQualityReportView view) {
        List<QualityFindingResponse> findings =
                view.findings().stream().map(QualityDtoMapper::toFindingResponse).toList();
        return new SubmissionQualityReportResponse(
                view.submissionId(),
                view.analyzed(),
                view.qualityScore().orElse(null),
                findings.size(),
                view.advisoryNote(),
                findings);
    }

    private static QualityFindingResponse toFindingResponse(QualityFinding finding) {
        return new QualityFindingResponse(
                finding.ruleCode(),
                finding.category(),
                finding.severity(),
                finding.lineNumber(),
                finding.message(),
                finding.suggestion());
    }
}
