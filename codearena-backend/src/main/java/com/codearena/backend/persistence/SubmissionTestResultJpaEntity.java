package com.codearena.backend.persistence;

import com.codearena.contracts.submission.TestCaseVerdict;
import com.codearena.domain.submission.SubmissionTestResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;

@Entity
@Table(name = "submission_test_results")
public class SubmissionTestResultJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_id", nullable = false)
    private long submissionId;

    @Column(name = "test_case_id", nullable = false)
    private long testCaseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "verdict", nullable = false, length = 30)
    private TestCaseVerdict verdict;

    @Column(name = "execution_time_ms", nullable = false)
    private int executionTimeMs;

    @Column(name = "memory_used_kb", nullable = false)
    private int memoryUsedKb;

    @Column(name = "actual_output_excerpt", columnDefinition = "TEXT")
    private String actualOutputExcerpt;

    protected SubmissionTestResultJpaEntity() {}

    static SubmissionTestResultJpaEntity fromDomain(
            long submissionId, SubmissionTestResult result) {
        SubmissionTestResultJpaEntity entity = new SubmissionTestResultJpaEntity();
        entity.id = result.id() > 0 ? result.id() : null;
        entity.submissionId = submissionId;
        entity.testCaseId = result.testCaseId();
        entity.verdict = result.verdict();
        entity.executionTimeMs = result.executionTimeMs();
        entity.memoryUsedKb = result.memoryUsedKb();
        entity.actualOutputExcerpt = result.actualOutputExcerpt().orElse(null);
        return entity;
    }

    SubmissionTestResult toDomain() {
        return new SubmissionTestResult(
                id,
                submissionId,
                testCaseId,
                verdict,
                executionTimeMs,
                memoryUsedKb,
                Optional.ofNullable(actualOutputExcerpt));
    }
}
