package com.codearena.contracts.learning;

import java.util.List;

public record SubmissionAiReviewResponse(
        long submissionId,
        GuidanceSource source,
        String summary,
        String complexityAssessment,
        List<String> improvementSuggestions,
        String advisoryNote) {

    public SubmissionAiReviewResponse {
        improvementSuggestions = List.copyOf(improvementSuggestions);
    }
}
