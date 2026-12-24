package com.codearena.domain.learning;

import java.util.List;

public record UserProgressView(
        long userId,
        String username,
        int currentRating,
        int rank,
        int totalAttempted,
        int totalSolved,
        double acceptanceRate,
        DifficultyBreakdown difficultyBreakdown,
        List<TopicPerformance> topicPerformance) {

    public UserProgressView {
        topicPerformance = List.copyOf(topicPerformance);
    }
}
