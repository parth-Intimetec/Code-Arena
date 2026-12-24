package com.codearena.domain.learning;

import java.util.List;

public record AiCodeReviewResult(
        String summary, String complexityAssessment, List<String> improvementSuggestions) {

    public AiCodeReviewResult {
        improvementSuggestions = List.copyOf(improvementSuggestions);
    }
}
