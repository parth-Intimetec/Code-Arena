package com.codearena.contracts.learning;

import java.util.List;

public record UserRecommendationsResponse(
        long userId,
        List<LearningRecommendationResponse> recommendations,
        String studyRoadmapSummary,
        GuidanceSource roadmapSource) {

    public UserRecommendationsResponse {
        recommendations = List.copyOf(recommendations);
    }
}
