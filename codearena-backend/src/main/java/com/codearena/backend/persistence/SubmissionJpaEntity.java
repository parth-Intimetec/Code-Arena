package com.codearena.backend.persistence;

import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.submission.Submission;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "submissions")
public class SubmissionJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private long userId;

    @Column(name = "problem_id", nullable = false)
    private long problemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "language", nullable = false, length = 20)
    private ProgrammingLanguage language;

    @Column(name = "file_name", nullable = false, length = 66)
    private String fileName;

    @Column(name = "source_code", nullable = false, columnDefinition = "MEDIUMTEXT")
    private String sourceCode;

    @Column(name = "code_sha256", nullable = false, length = 64)
    private String codeSha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SubmissionStatus status;

    @Column(name = "passed_cases", nullable = false)
    private int passedCases;

    @Column(name = "total_cases", nullable = false)
    private int totalCases;

    @Column(name = "execution_time_ms", nullable = false)
    private int executionTimeMs;

    @Column(name = "memory_used_kb", nullable = false)
    private int memoryUsedKb;

    @Column(name = "compiler_output", columnDefinition = "TEXT")
    private String compilerOutput;

    @Column(name = "quality_score")
    private Byte qualityScore;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected SubmissionJpaEntity() {}

    static SubmissionJpaEntity fromDomain(Submission submission) {
        SubmissionJpaEntity entity = new SubmissionJpaEntity();
        entity.id = submission.id() > 0 ? submission.id() : null;
        entity.userId = submission.userId();
        entity.problemId = submission.problemId();
        entity.language = submission.language();
        entity.fileName = submission.fileName();
        entity.sourceCode = submission.sourceCode();
        entity.codeSha256 = submission.codeSha256();
        entity.status = submission.status();
        entity.passedCases = submission.passedTestCases();
        entity.totalCases = submission.totalTestCases();
        entity.executionTimeMs = submission.executionTimeMs();
        entity.memoryUsedKb = submission.memoryUsedKb();
        entity.compilerOutput = submission.compilerOutput().orElse(null);
        entity.qualityScore = submission.qualityScore().map(Integer::byteValue).orElse(null);
        entity.createdAt = submission.createdAt();
        entity.completedAt = submission.completedAt().orElse(null);
        return entity;
    }

    Submission toDomain() {
        return new Submission(
                id,
                userId,
                problemId,
                language,
                fileName,
                sourceCode,
                codeSha256,
                status,
                passedCases,
                totalCases,
                executionTimeMs,
                memoryUsedKb,
                Optional.ofNullable(compilerOutput),
                Optional.ofNullable(qualityScore).map(Byte::intValue),
                createdAt,
                Optional.ofNullable(completedAt));
    }
}
