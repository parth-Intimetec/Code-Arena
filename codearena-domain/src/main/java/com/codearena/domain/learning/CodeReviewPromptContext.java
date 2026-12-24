package com.codearena.domain.learning;

import com.codearena.contracts.submission.SubmissionStatus;
import java.util.List;

public record CodeReviewPromptContext(
        String problemTitle,
        SubmissionStatus verdict,
        int passedTests,
        int totalTests,
        String sourceCode,
        List<String> qualityFindings) {

    public CodeReviewPromptContext {
        qualityFindings = List.copyOf(qualityFindings);
    }
}
