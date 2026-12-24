package com.codearena.backend.web;

import com.codearena.contracts.learning.AiStatusResponse;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.DifficultyBreakdownResponse;
import com.codearena.contracts.learning.LeaderboardEntryResponse;
import com.codearena.contracts.learning.LearningRecommendationResponse;
import com.codearena.contracts.learning.RecommendedProblemResponse;
import com.codearena.contracts.learning.SubmissionAiReviewResponse;
import com.codearena.contracts.learning.TopicPerformanceResponse;
import com.codearena.contracts.learning.UserProgressResponse;
import com.codearena.contracts.learning.UserRecommendationsResponse;
import com.codearena.domain.learning.AiStatusView;
import com.codearena.domain.learning.CoachGuidance;
import com.codearena.domain.learning.DifficultyBreakdown;
import com.codearena.domain.learning.LeaderboardEntry;
import com.codearena.domain.learning.RecommendedProblem;
import com.codearena.domain.learning.SubmissionAiReview;
import com.codearena.domain.learning.TopicPerformance;
import com.codearena.domain.learning.TopicRecommendation;
import com.codearena.domain.learning.UserProgressView;
import com.codearena.domain.learning.UserRecommendationsView;
import java.util.List;

final class LearningDtoMapper {

    private LearningDtoMapper() {}

    static CoachGuidanceResponse toGuidanceResponse(CoachGuidance guidance) {
        return new CoachGuidanceResponse(
                guidance.problemId(),
                guidance.hintLevel(),
                guidance.mode(),
                guidance.source(),
                guidance.guidanceMessage(),
                guidance.guidingQuestions(),
                guidance.suggestedConcepts(),
                guidance.advisoryNote());
    }

    static SubmissionAiReviewResponse toReviewResponse(SubmissionAiReview review) {
        return new SubmissionAiReviewResponse(
                review.submissionId(),
                review.source(),
                review.summary(),
                review.complexityAssessment(),
                review.improvementSuggestions(),
                review.advisoryNote());
    }

    static UserProgressResponse toProgressResponse(UserProgressView view) {
        DifficultyBreakdown b = view.difficultyBreakdown();
        List<TopicPerformanceResponse> topics =
                view.topicPerformance().stream()
                        .map(LearningDtoMapper::toTopicPerformance)
                        .toList();
        return new UserProgressResponse(
                view.userId(),
                view.username(),
                view.currentRating(),
                view.rank(),
                view.totalAttempted(),
                view.totalSolved(),
                view.acceptanceRate(),
                new DifficultyBreakdownResponse(b.easySolved(), b.mediumSolved(), b.hardSolved()),
                topics);
    }

    static UserRecommendationsResponse toRecommendationsResponse(UserRecommendationsView view) {
        List<LearningRecommendationResponse> recs =
                view.recommendations().stream().map(LearningDtoMapper::toRecommendation).toList();
        return new UserRecommendationsResponse(
                view.userId(), recs, view.studyRoadmapSummary(), view.roadmapSource());
    }

    static LeaderboardEntryResponse toLeaderboardEntry(LeaderboardEntry entry) {
        return new LeaderboardEntryResponse(
                entry.rank(),
                entry.userId(),
                entry.username(),
                entry.rating(),
                entry.problemsSolved());
    }

    static AiStatusResponse toAiStatus(AiStatusView view) {
        return new AiStatusResponse(view.provider(), view.enabled(), view.circuitBreakerState());
    }

    private static TopicPerformanceResponse toTopicPerformance(TopicPerformance tp) {
        return new TopicPerformanceResponse(
                tp.topicCode(),
                tp.topicName(),
                tp.attemptedProblems(),
                tp.solvedProblems(),
                tp.acceptanceRate(),
                tp.recentFailureStreak());
    }

    private static LearningRecommendationResponse toRecommendation(TopicRecommendation rec) {
        List<RecommendedProblemResponse> problems =
                rec.recommendedProblems().stream()
                        .map(LearningDtoMapper::toRecommendedProblem)
                        .toList();
        return new LearningRecommendationResponse(
                rec.topicCode(),
                rec.topicName(),
                rec.reason(),
                rec.suggestedConcepts(),
                rec.recommendedDifficulty(),
                problems);
    }

    private static RecommendedProblemResponse toRecommendedProblem(RecommendedProblem p) {
        return new RecommendedProblemResponse(p.problemId(), p.slug(), p.title(), p.difficulty());
    }
}
