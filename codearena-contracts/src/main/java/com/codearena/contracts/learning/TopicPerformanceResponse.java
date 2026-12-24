package com.codearena.contracts.learning;

public record TopicPerformanceResponse(
        String topicCode,
        String topicName,
        int attemptedProblems,
        int solvedProblems,
        double acceptanceRate,
        int recentFailureStreak) {}
