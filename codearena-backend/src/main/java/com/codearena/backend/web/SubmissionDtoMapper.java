package com.codearena.backend.web;

import com.codearena.contracts.submission.SubmissionAcceptedResponse;
import com.codearena.contracts.submission.SubmissionResultResponse;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import com.codearena.contracts.submission.TestCaseResultResponse;
import com.codearena.domain.submission.Submission;
import com.codearena.domain.submission.SubmissionResultView;
import com.codearena.domain.submission.SubmissionSummaryView;
import com.codearena.domain.submission.SubmissionTestCaseView;
import java.util.List;

final class SubmissionDtoMapper {

    private SubmissionDtoMapper() {}

    static SubmissionAcceptedResponse toAcceptedResponse(Submission submission) {
        return new SubmissionAcceptedResponse(
                submission.id(), submission.status(), "Submission accepted for evaluation");
    }

    static SubmissionSummaryResponse toSummaryResponse(SubmissionSummaryView view) {
        Submission sub = view.submission();
        return new SubmissionSummaryResponse(
                sub.id(),
                sub.problemId(),
                view.problemTitle(),
                sub.status(),
                sub.passedTestCases(),
                sub.totalTestCases(),
                sub.executionTimeMs(),
                sub.memoryUsedKb(),
                sub.createdAt(),
                sub.completedAt().orElse(null));
    }

    static SubmissionResultResponse toResultResponse(SubmissionResultView view) {
        Submission sub = view.submission();
        List<TestCaseResultResponse> results =
                view.testCaseResults().stream()
                        .map(SubmissionDtoMapper::toTestCaseResultResponse)
                        .toList();
        return new SubmissionResultResponse(
                sub.id(),
                sub.problemId(),
                sub.status(),
                sub.passedTestCases(),
                sub.totalTestCases(),
                sub.executionTimeMs(),
                sub.memoryUsedKb(),
                sub.compilerOutput().orElse(null),
                results,
                sub.createdAt(),
                sub.completedAt().orElse(null));
    }

    private static TestCaseResultResponse toTestCaseResultResponse(SubmissionTestCaseView view) {
        return new TestCaseResultResponse(
                view.testCaseId(),
                view.visibility(),
                view.verdict(),
                view.executionTimeMs(),
                view.memoryUsedKb(),
                view.input().orElse(null),
                view.expectedOutput().orElse(null),
                view.actualOutput().orElse(null));
    }
}
