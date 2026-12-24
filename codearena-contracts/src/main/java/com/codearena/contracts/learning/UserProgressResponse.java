package com.codearena.contracts.learning;

import java.util.List;

public record UserProgressResponse(
        long userId,
        String username,
        int currentRating,
        int rank,
        int totalAttempted,
        int totalSolved,
        double acceptanceRate,
        DifficultyBreakdownResponse difficultyBreakdown,
        List<TopicPerformanceResponse> topicPerformance) {

    public UserProgressResponse {
        topicPerformance = List.copyOf(topicPerformance);
    }
}
