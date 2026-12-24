package com.codearena.domain.learning;

import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.LeaderboardRepositoryPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.RatingHistoryRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;

public record ProgressServiceDependencies(
        UserRepositoryPort userRepository,
        UserProgressRepositoryPort progressRepository,
        UserTopicStatsRepositoryPort topicStatsRepository,
        RatingHistoryRepositoryPort ratingHistoryRepository,
        LeaderboardRepositoryPort leaderboardRepository,
        ProblemRepositoryPort problemRepository,
        TopicRepositoryPort topicRepository,
        EloRatingCalculator eloCalculator,
        RecommendationPolicy recommendationPolicy,
        ClockPort clockPort) {}
