package com.codearena.domain.submission;

import com.codearena.contracts.submission.ProgrammingLanguage;
import com.codearena.contracts.submission.SubmissionStatus;
import com.codearena.domain.exception.SubmissionStateException;
import java.time.Instant;
import java.util.Optional;

public record Submission(
        long id,
        long userId,
        long problemId,
        ProgrammingLanguage language,
        String fileName,
        String sourceCode,
        String codeSha256,
        SubmissionStatus status,
        int passedTestCases,
        int totalTestCases,
        int executionTimeMs,
        int memoryUsedKb,
        Optional<String> compilerOutput,
        Optional<Integer> qualityScore,
        Instant createdAt,
        Optional<Instant> completedAt) {

    public boolean isTerminal() {
        return status != SubmissionStatus.QUEUED
                && status != SubmissionStatus.COMPILING
                && status != SubmissionStatus.RUNNING;
    }

    public Submission markCompiling() {
        if (status != SubmissionStatus.QUEUED) {
            throw new SubmissionStateException("Cannot transition to COMPILING from " + status);
        }
        return copyWithStatus(SubmissionStatus.COMPILING);
    }

    public Submission markRunning() {
        if (status != SubmissionStatus.COMPILING) {
            throw new SubmissionStateException("Cannot transition to RUNNING from " + status);
        }
        return copyWithStatus(SubmissionStatus.RUNNING);
    }

    public Submission complete(SubmissionCompletion completion) {
        validateCompletionTransition(completion.terminalStatus());
        return new Submission(
                id,
                userId,
                problemId,
                language,
                fileName,
                sourceCode,
                codeSha256,
                completion.terminalStatus(),
                completion.passedTestCases(),
                completion.totalTestCases(),
                completion.executionTimeMs(),
                completion.memoryUsedKb(),
                completion.compilerOutput(),
                qualityScore,
                createdAt,
                Optional.of(completion.completedAt()));
    }

    public Submission failInternal(String reason, Instant finishedAt) {
        if (isTerminal()) {
            throw new SubmissionStateException("Submission is already terminal: " + status);
        }
        return new Submission(
                id,
                userId,
                problemId,
                language,
                fileName,
                sourceCode,
                codeSha256,
                SubmissionStatus.INTERNAL_ERROR,
                passedTestCases,
                totalTestCases,
                executionTimeMs,
                memoryUsedKb,
                Optional.of(reason),
                qualityScore,
                createdAt,
                Optional.of(finishedAt));
    }

    public Submission withQualityScore(int score) {
        return new Submission(
                id,
                userId,
                problemId,
                language,
                fileName,
                sourceCode,
                codeSha256,
                status,
                passedTestCases,
                totalTestCases,
                executionTimeMs,
                memoryUsedKb,
                compilerOutput,
                Optional.of(score),
                createdAt,
                completedAt);
    }

    private void validateCompletionTransition(SubmissionStatus nextStatus) {
        if (isTerminal() || isNonTerminalTarget(nextStatus)) {
            throw new SubmissionStateException(
                    "Invalid terminal transition from " + status + " to " + nextStatus);
        }
        if (status == SubmissionStatus.QUEUED) {
            throw new SubmissionStateException("Cannot complete submission directly from QUEUED");
        }
        if (status == SubmissionStatus.COMPILING
                && nextStatus != SubmissionStatus.COMPILATION_ERROR
                && nextStatus != SubmissionStatus.INTERNAL_ERROR) {
            throw new SubmissionStateException(
                    "From COMPILING only COMPILATION_ERROR or INTERNAL_ERROR is allowed, got "
                            + nextStatus);
        }
    }

    private boolean isNonTerminalTarget(SubmissionStatus nextStatus) {
        return nextStatus == SubmissionStatus.QUEUED
                || nextStatus == SubmissionStatus.COMPILING
                || nextStatus == SubmissionStatus.RUNNING;
    }

    private Submission copyWithStatus(SubmissionStatus nextStatus) {
        return new Submission(
                id,
                userId,
                problemId,
                language,
                fileName,
                sourceCode,
                codeSha256,
                nextStatus,
                passedTestCases,
                totalTestCases,
                executionTimeMs,
                memoryUsedKb,
                compilerOutput,
                qualityScore,
                createdAt,
                completedAt);
    }

    public record SubmissionCompletion(
            SubmissionStatus terminalStatus,
            int passedTestCases,
            int totalTestCases,
            int executionTimeMs,
            int memoryUsedKb,
            Optional<String> compilerOutput,
            Instant completedAt) {}
}
