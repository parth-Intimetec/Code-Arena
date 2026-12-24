package com.codearena.cli.format;

import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.problem.ProblemDetailResponse;
import com.codearena.contracts.problem.ProblemSummaryResponse;
import com.codearena.contracts.problem.TestCasePublicResponse;
import com.codearena.contracts.problem.TopicResponse;
import java.nio.file.Path;
import java.util.List;

public class CatalogRenderer {

    public String renderTopics(List<TopicResponse> topics) {
        if (topics.isEmpty()) {
            return "No topics found.";
        }
        AsciiTable table = AsciiTable.of("CODE", "NAME", "DESCRIPTION");
        for (TopicResponse topic : topics) {
            table.addRow(topic.code(), topic.name(), topic.description());
        }
        return table.render();
    }

    public String renderProblemList(PageResponse<ProblemSummaryResponse> page) {
        if (page.items().isEmpty()) {
            return "No problems matched your filter.";
        }
        AsciiTable table = AsciiTable.of("ID", "SLUG", "TITLE", "DIFFICULTY", "RATING", "TOPICS");
        for (ProblemSummaryResponse problem : page.items()) {
            String topicList =
                    String.join(", ", problem.topics().stream().map(TopicResponse::code).toList());
            table.addRow(
                    problem.id(),
                    problem.slug(),
                    problem.title(),
                    problem.difficulty(),
                    problem.difficultyRating(),
                    topicList);
        }
        return table.render()
                + "\nPage "
                + page.page()
                + " | Total elements: "
                + page.totalElements();
    }

    public String renderProblemDetail(ProblemDetailResponse problem) {
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, problem);
        sb.append("\n").append(problem.descriptionMd().trim()).append("\n");
        appendConstraints(sb, problem.constraints());
        appendSamples(sb, problem.sampleTestCases());
        return sb.toString();
    }

    public String renderStarterSaved(long problemId, String slug, Path outputPath) {
        return "[OK] Saved starter file for problem #"
                + problemId
                + " ("
                + slug
                + ") -> "
                + outputPath.toAbsolutePath();
    }

    private void appendHeader(StringBuilder sb, ProblemDetailResponse problem) {
        sb.append("============================================================\n");
        sb.append("#")
                .append(problem.id())
                .append("  ")
                .append(problem.title())
                .append("  [")
                .append(problem.difficulty())
                .append(" | Rating ")
                .append(problem.difficultyRating())
                .append("]\n");
        sb.append("Limits: ")
                .append(problem.timeLimitMs())
                .append(" ms | ")
                .append(problem.memoryLimitKb() / 1024)
                .append(" MB | Policy: ")
                .append(problem.comparisonPolicy())
                .append("\n");
        sb.append("============================================================");
    }

    private void appendConstraints(StringBuilder sb, List<String> constraints) {
        sb.append("\nConstraints:\n");
        for (String constraint : constraints) {
            sb.append("  - ").append(constraint).append('\n');
        }
    }

    private void appendSamples(StringBuilder sb, List<TestCasePublicResponse> samples) {
        sb.append("\nSample / Public Test Cases:\n");
        for (TestCasePublicResponse tc : samples) {
            sb.append("--- [")
                    .append(tc.visibility())
                    .append("] Case #")
                    .append(tc.sortOrder())
                    .append(" ---\n");
            sb.append("Input:\n").append(tc.input().trim()).append('\n');
            sb.append("Expected:\n").append(tc.expectedOutput().trim()).append('\n');
        }
    }
}
