package com.codearena.cli.format;

import com.codearena.cli.client.CliApiException;
import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.learning.AiStatusResponse;
import com.codearena.contracts.learning.CoachGuidanceResponse;
import com.codearena.contracts.learning.GuidanceSource;
import com.codearena.contracts.learning.LeaderboardEntryResponse;
import com.codearena.contracts.learning.LearningRecommendationResponse;
import com.codearena.contracts.learning.SubmissionAiReviewResponse;
import com.codearena.contracts.learning.TopicPerformanceResponse;
import com.codearena.contracts.learning.UserProgressResponse;
import com.codearena.contracts.learning.UserRecommendationsResponse;
import com.codearena.contracts.quality.QualityRuleResponse;
import java.util.List;

public class LearningRenderer {

    public String renderGuidance(CoachGuidanceResponse response) {
        StringBuilder sb = new StringBuilder();
        sb.append(sourceBadge(response.source()))
                .append(" Coach (Problem #")
                .append(response.problemId())
                .append(", Level ")
                .append(response.hintLevel())
                .append(", ")
                .append(response.mode())
                .append(")\n");
        sb.append(response.guidanceMessage().trim()).append('\n');
        appendNumbered(sb, "Guiding Questions:", response.guidingQuestions());
        if (!response.suggestedConcepts().isEmpty()) {
            sb.append("\nConcepts: ")
                    .append(String.join(", ", response.suggestedConcepts()))
                    .append('\n');
        }
        sb.append("Note: ").append(response.advisoryNote());
        return sb.toString();
    }

    public String renderReview(SubmissionAiReviewResponse review) {
        StringBuilder sb = new StringBuilder();
        sb.append(sourceBadge(review.source()))
                .append(" Code Review (Submission #")
                .append(review.submissionId())
                .append(")\n");
        sb.append("Summary: ").append(review.summary().trim()).append('\n');
        sb.append("Complexity: ").append(review.complexityAssessment().trim()).append('\n');
        appendNumbered(sb, "Improvement Suggestions:", review.improvementSuggestions());
        sb.append("\nNote: ").append(review.advisoryNote());
        return sb.toString();
    }

    public String renderProgress(UserProgressResponse progress) {
        StringBuilder sb = new StringBuilder();
        sb.append("User: ")
                .append(progress.username())
                .append(" | Rating: ")
                .append(progress.currentRating())
                .append(" | Rank: #")
                .append(progress.rank())
                .append('\n');
        sb.append("Solved: ")
                .append(progress.totalSolved())
                .append("/")
                .append(progress.totalAttempted())
                .append(String.format(" (%.1f%%)", progress.acceptanceRate() * 100.0))
                .append(" | EASY=")
                .append(progress.difficultyBreakdown().easySolved())
                .append(" MEDIUM=")
                .append(progress.difficultyBreakdown().mediumSolved())
                .append(" HARD=")
                .append(progress.difficultyBreakdown().hardSolved());
        appendTopicPerformance(sb, progress.topicPerformance());
        return sb.toString();
    }

    public String renderRecommendations(UserRecommendationsResponse view) {
        StringBuilder sb = new StringBuilder();
        sb.append(sourceBadge(view.roadmapSource())).append(" Study Recommendations\n");
        sb.append(view.studyRoadmapSummary().trim()).append('\n');
        for (LearningRecommendationResponse rec : view.recommendations()) {
            sb.append("\n- ")
                    .append(rec.topicName())
                    .append(" (")
                    .append(rec.topicCode())
                    .append("): ");
            sb.append(rec.reason()).append(" Suggested: ").append(rec.recommendedDifficulty());
        }
        return sb.toString();
    }

    public String renderLeaderboard(PageResponse<LeaderboardEntryResponse> page) {
        if (page.items().isEmpty()) {
            return "Leaderboard is empty.";
        }
        AsciiTable table = AsciiTable.of("RANK", "USERNAME", "RATING", "SOLVED");
        for (LeaderboardEntryResponse entry : page.items()) {
            table.addRow(entry.rank(), entry.username(), entry.rating(), entry.problemsSolved());
        }
        return table.render()
                + "\nPage "
                + page.page()
                + " | Total elements: "
                + page.totalElements();
    }

    public String renderQualityRules(List<QualityRuleResponse> rules) {
        AsciiTable table = AsciiTable.of("RULE", "CATEGORY", "SEVERITY", "PENALTY", "ENABLED");
        for (QualityRuleResponse rule : rules) {
            table.addRow(
                    rule.ruleCode(),
                    rule.category(),
                    rule.defaultSeverity(),
                    rule.penaltyPoints(),
                    rule.enabled());
        }
        return table.render();
    }

    public String renderAiStatus(AiStatusResponse status) {
        return "AI Coach Status -> provider="
                + status.provider()
                + ", enabled="
                + status.enabled()
                + ", circuitBreaker="
                + status.circuitBreakerState();
    }

    public String renderError(CliApiException ex) {
        return ex.toFriendlyMessage();
    }

    private String sourceBadge(GuidanceSource source) {
        return source == GuidanceSource.AI ? "[AI]" : "[FALLBACK]";
    }

    private void appendNumbered(StringBuilder sb, String heading, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        sb.append('\n').append(heading).append('\n');
        for (int i = 0; i < items.size(); i++) {
            sb.append("  ").append(i + 1).append(". ").append(items.get(i)).append('\n');
        }
    }

    private void appendTopicPerformance(StringBuilder sb, List<TopicPerformanceResponse> stats) {
        if (stats.isEmpty()) {
            return;
        }
        AsciiTable table = AsciiTable.of("TOPIC", "ATTEMPTED", "SOLVED", "ACC%", "STREAK");
        for (TopicPerformanceResponse row : stats) {
            table.addRow(
                    row.topicCode(),
                    row.attemptedProblems(),
                    row.solvedProblems(),
                    String.format("%.0f%%", row.acceptanceRate() * 100.0),
                    row.recentFailureStreak());
        }
        sb.append('\n').append(table.render());
    }
}
