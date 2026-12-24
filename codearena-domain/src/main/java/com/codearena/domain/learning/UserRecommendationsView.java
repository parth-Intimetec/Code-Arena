package com.codearena.domain.learning;

import com.codearena.contracts.learning.GuidanceSource;
import java.util.List;

public record UserRecommendationsView(
        long userId,
        List<TopicRecommendation> recommendations,
        String studyRoadmapSummary,
        GuidanceSource roadmapSource) {

    public UserRecommendationsView {
        recommendations = List.copyOf(recommendations);
    }
}
