package com.codearena.backend.persistence;

import com.codearena.contracts.quality.QualityCategory;
import com.codearena.contracts.quality.QualitySeverity;
import com.codearena.domain.quality.QualityFinding;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "submission_quality_findings")
public class SubmissionQualityFindingJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_id", nullable = false)
    private long submissionId;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private QualityCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 16)
    private QualitySeverity severity;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "suggestion", nullable = false, columnDefinition = "TEXT")
    private String suggestion;

    protected SubmissionQualityFindingJpaEntity() {}

    static SubmissionQualityFindingJpaEntity fromDomain(long submissionId, QualityFinding finding) {
        SubmissionQualityFindingJpaEntity entity = new SubmissionQualityFindingJpaEntity();
        entity.submissionId = submissionId;
        entity.ruleCode = finding.ruleCode();
        entity.category = finding.category();
        entity.severity = finding.severity();
        entity.lineNumber = finding.lineNumber();
        entity.message = finding.message();
        entity.suggestion = finding.suggestion();
        return entity;
    }

    QualityFinding toDomain() {
        return new QualityFinding(ruleCode, category, severity, lineNumber, message, suggestion);
    }
}
