package com.codearena.domain.learning;

import com.codearena.contracts.learning.GuidanceSource;
import com.codearena.contracts.problem.Difficulty;
import com.codearena.domain.common.PageRequest;
import com.codearena.domain.exception.AccessDeniedDomainException;
import com.codearena.domain.exception.AiProviderUnavailableException;
import com.codearena.domain.identity.AuthenticatedActor;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.Topic;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class LearningRecommendationService {

    private static final int MAX_PROBLEMS_PER_TOPIC = 3;

    private final RecommendationDependencies deps;

    public LearningRecommendationService(RecommendationDependencies deps) {
        this.deps = deps;
    }

    public UserRecommendationsView getRecommendations(AuthenticatedActor actor, long targetUserId) {
        if (!actor.isAdmin() && actor.userId() != targetUserId) {
            throw new AccessDeniedDomainException(
                    "You do not have permission to view these recommendations");
        }
        List<TopicRecommendation> recommendations = computeRecommendations(targetUserId);
        return buildView(targetUserId, recommendations);
    }

    private List<TopicRecommendation> computeRecommendations(long userId) {
        Map<Long, Topic> topicsById =
                deps.topicRepository().findAllOrderByCode().stream()
                        .collect(Collectors.toMap(Topic::id, Function.identity()));
        Set<Long> solvedIds =
                deps.progressRepository().findByUserId(userId).stream()
                        .filter(UserProblemProgress::isSolved)
                        .map(UserProblemProgress::problemId)
                        .collect(Collectors.toSet());
        return deps.topicStatsRepository().findByUserIdOrderByStreakDesc(userId).stream()
                .filter(deps.policy()::isWeakTopic)
                .filter(s -> topicsById.containsKey(s.topicId()))
                .map(s -> toRecommendation(s, topicsById.get(s.topicId()), solvedIds))
                .toList();
    }

    private TopicRecommendation toRecommendation(
            UserTopicStats stats, Topic topic, Set<Long> solvedIds) {
        Difficulty suggested = deps.policy().suggestDifficulty(stats);
        ProblemFilter filter =
                ProblemFilter.activeOnly(
                        Optional.empty(), Optional.of(topic.code()), Optional.empty());
        List<Problem> candidates =
                deps.problemRepository().findAll(filter, new PageRequest(0, 20)).items();
        List<RecommendedProblem> problems =
                deps.policy()
                        .selectUnsolvedProblems(
                                candidates, solvedIds, suggested, MAX_PROBLEMS_PER_TOPIC);
        String reason =
                "Recent logic failure streak of "
                        + stats.recentFailureStreak()
                        + " in "
                        + topic.name()
                        + ".";
        return new TopicRecommendation(
                topic.code(),
                topic.name(),
                reason,
                List.of(topic.description()),
                suggested,
                problems);
    }

    private UserRecommendationsView buildView(
            long userId, List<TopicRecommendation> recommendations) {
        if (recommendations.isEmpty()) {
            return new UserRecommendationsView(
                    userId,
                    List.of(),
                    "No repeated logic failure streaks detected. Continue solving progressively"
                            + " harder problems.",
                    GuidanceSource.FALLBACK_DETERMINISTIC);
        }
        if (deps.aiRuntimeControl().isAiEnabled()) {
            try {
                String summary = deps.aiCoachPort().generateRoadmapSummary(recommendations);
                return new UserRecommendationsView(
                        userId, recommendations, summary, GuidanceSource.AI);
            } catch (AiProviderUnavailableException ignored) {
                // Fall back to deterministic summary below.
            }
        }
        return new UserRecommendationsView(
                userId,
                recommendations,
                deterministicRoadmap(recommendations),
                GuidanceSource.FALLBACK_DETERMINISTIC);
    }

    private String deterministicRoadmap(List<TopicRecommendation> recommendations) {
        String topics =
                recommendations.stream()
                        .map(TopicRecommendation::topicName)
                        .collect(Collectors.joining(", "));
        return "Prioritize revisiting: " + topics + ". Practice the suggested unsolved problems.";
    }
}
