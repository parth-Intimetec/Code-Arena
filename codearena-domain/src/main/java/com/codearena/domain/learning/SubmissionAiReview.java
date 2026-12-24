package com.codearena.domain.learning;

import com.codearena.contracts.learning.GuidanceSource;
import java.util.List;

public record SubmissionAiReview(
        long submissionId,
        GuidanceSource source,
        String summary,
        String complexityAssessment,
        List<String> improvementSuggestions,
        String advisoryNote) {

    public SubmissionAiReview {
        improvementSuggestions = List.copyOf(improvementSuggestions);
    }
}
