package com.codearena.domain.submission;

import java.util.List;

public record SubmissionResultView(
        Submission submission, List<SubmissionTestCaseView> testCaseResults) {

    public SubmissionResultView {
        testCaseResults = List.copyOf(testCaseResults);
    }
}
