package com.codearena.domain.learning;

import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.port.TopicRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;

public record RecommendationDependencies(
        UserTopicStatsRepositoryPort topicStatsRepository,
        UserProgressRepositoryPort progressRepository,
        TopicRepositoryPort topicRepository,
        ProblemRepositoryPort problemRepository,
        RecommendationPolicy policy,
        AiCoachPort aiCoachPort,
        AiRuntimeControlPort aiRuntimeControl) {}
