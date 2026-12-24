package com.codearena.domain.learning;

public record TopicPerformance(
        String topicCode,
        String topicName,
        int attemptedProblems,
        int solvedProblems,
        double acceptanceRate,
        int recentFailureStreak) {}
