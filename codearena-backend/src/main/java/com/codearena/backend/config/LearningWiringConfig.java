package com.codearena.backend.config;

import com.codearena.backend.config.DomainWiringConfig.ProblemStores;
import com.codearena.domain.learning.AiAdministrationService;
import com.codearena.domain.learning.CoachServiceDependencies;
import com.codearena.domain.learning.CodeLeakGuardPolicy;
import com.codearena.domain.learning.EloRatingCalculator;
import com.codearena.domain.learning.LearningRecommendationService;
import com.codearena.domain.learning.ProblemCoachService;
import com.codearena.domain.learning.ProgressAndRatingService;
import com.codearena.domain.learning.ProgressServiceDependencies;
import com.codearena.domain.learning.RecommendationDependencies;
import com.codearena.domain.learning.RecommendationPolicy;
import com.codearena.domain.port.AiCoachPort;
import com.codearena.domain.port.AiRuntimeControlPort;
import com.codearena.domain.port.AuditLogPort;
import com.codearena.domain.port.ClockPort;
import com.codearena.domain.port.LeaderboardRepositoryPort;
import com.codearena.domain.port.RatingHistoryRepositoryPort;
import com.codearena.domain.port.SubmissionQualityRepositoryPort;
import com.codearena.domain.port.SubmissionRepositoryPort;
import com.codearena.domain.port.UserProgressRepositoryPort;
import com.codearena.domain.port.UserRepositoryPort;
import com.codearena.domain.port.UserTopicStatsRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LearningWiringConfig {

    @Bean
    EloRatingCalculator eloRatingCalculator() {
        return new EloRatingCalculator();
    }

    @Bean
    CodeLeakGuardPolicy codeLeakGuardPolicy() {
        return new CodeLeakGuardPolicy();
    }

    @Bean
    RecommendationPolicy recommendationPolicy() {
        return new RecommendationPolicy();
    }

    @Bean
    LearningStores learningStores(
            UserProgressRepositoryPort progressRepository,
            UserTopicStatsRepositoryPort topicStatsRepository,
            RatingHistoryRepositoryPort ratingHistoryRepository,
            LeaderboardRepositoryPort leaderboardRepository) {
        return new LearningStores(
                progressRepository,
                topicStatsRepository,
                ratingHistoryRepository,
                leaderboardRepository);
    }

    @Bean
    ProgressAndRatingService progressAndRatingService(
            UserRepositoryPort userRepository,
            LearningStores learningStores,
            ProblemStores problemStores,
            ProgressSupport support) {
        ProgressServiceDependencies deps =
                new ProgressServiceDependencies(
                        userRepository,
                        learningStores.progressRepository(),
                        learningStores.topicStatsRepository(),
                        learningStores.ratingHistoryRepository(),
                        learningStores.leaderboardRepository(),
                        problemStores.problemRepository(),
                        problemStores.topicRepository(),
                        support.eloCalculator(),
                        support.recommendationPolicy(),
                        support.clockPort());
        return new ProgressAndRatingService(deps);
    }

    @Bean
    ProgressSupport progressSupport(
            EloRatingCalculator eloCalculator,
            RecommendationPolicy recommendationPolicy,
            ClockPort clockPort) {
        return new ProgressSupport(eloCalculator, recommendationPolicy, clockPort);
    }

    @Bean
    CoachSubmissions coachSubmissions(
            SubmissionRepositoryPort submissionRepository,
            SubmissionQualityRepositoryPort qualityRepository) {
        return new CoachSubmissions(submissionRepository, qualityRepository);
    }

    @Bean
    AiPorts aiPorts(AiCoachPort aiCoachPort, AiRuntimeControlPort aiRuntimeControl) {
        return new AiPorts(aiCoachPort, aiRuntimeControl);
    }

    @Bean
    ProblemCoachService problemCoachService(
            ProblemStores problemStores,
            CoachSubmissions submissions,
            LearningStores learningStores,
            CoachSupport support) {
        CoachServiceDependencies deps =
                new CoachServiceDependencies(
                        problemStores.problemRepository(),
                        problemStores.hintRepository(),
                        submissions.submissionRepository(),
                        submissions.qualityRepository(),
                        learningStores.progressRepository(),
                        support.aiPorts().aiCoachPort(),
                        support.aiPorts().aiRuntimeControl(),
                        support.codeLeakGuard(),
                        support.clockPort());
        return new ProblemCoachService(deps);
    }

    @Bean
    CoachSupport coachSupport(
            AiPorts aiPorts, CodeLeakGuardPolicy codeLeakGuard, ClockPort clockPort) {
        return new CoachSupport(aiPorts, codeLeakGuard, clockPort);
    }

    @Bean
    LearningRecommendationService learningRecommendationService(
            LearningStores learningStores,
            ProblemStores problemStores,
            RecommendationPolicy policy,
            AiPorts aiPorts) {
        RecommendationDependencies deps =
                new RecommendationDependencies(
                        learningStores.topicStatsRepository(),
                        learningStores.progressRepository(),
                        problemStores.topicRepository(),
                        problemStores.problemRepository(),
                        policy,
                        aiPorts.aiCoachPort(),
                        aiPorts.aiRuntimeControl());
        return new LearningRecommendationService(deps);
    }

    @Bean
    AiAdministrationService aiAdministrationService(
            AiRuntimeControlPort runtimeControl, AuditLogPort auditLogPort, ClockPort clockPort) {
        return new AiAdministrationService(runtimeControl, auditLogPort, clockPort);
    }

    record LearningStores(
            UserProgressRepositoryPort progressRepository,
            UserTopicStatsRepositoryPort topicStatsRepository,
            RatingHistoryRepositoryPort ratingHistoryRepository,
            LeaderboardRepositoryPort leaderboardRepository) {}

    record ProgressSupport(
            EloRatingCalculator eloCalculator,
            RecommendationPolicy recommendationPolicy,
            ClockPort clockPort) {}

    record CoachSubmissions(
            SubmissionRepositoryPort submissionRepository,
            SubmissionQualityRepositoryPort qualityRepository) {}

    record AiPorts(AiCoachPort aiCoachPort, AiRuntimeControlPort aiRuntimeControl) {}

    record CoachSupport(AiPorts aiPorts, CodeLeakGuardPolicy codeLeakGuard, ClockPort clockPort) {}
}
