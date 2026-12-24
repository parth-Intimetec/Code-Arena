package com.codearena.cli.format;

import com.codearena.contracts.common.PageResponse;
import com.codearena.contracts.quality.QualityFindingResponse;
import com.codearena.contracts.quality.SubmissionQualityReportResponse;
import com.codearena.contracts.submission.SubmissionResultResponse;
import com.codearena.contracts.submission.SubmissionSummaryResponse;
import com.codearena.contracts.submission.TestCaseResultResponse;

public class SubmissionRenderer {

    public String renderSummaryList(PageResponse<SubmissionSummaryResponse> page) {
        if (page.items().isEmpty()) {
            return "No submissions yet.";
        }
        AsciiTable table = AsciiTable.of("ID", "PROBLEM", "STATUS", "TESTS", "TIME(MS)", "CREATED");
        for (SubmissionSummaryResponse sub : page.items()) {
            table.addRow(
                    sub.submissionId(),
                    sub.problemTitle(),
                    "[" + sub.status() + "]",
                    sub.passedTestCases() + "/" + sub.totalTestCases(),
                    sub.executionTimeMs(),
                    sub.createdAt());
        }
        return table.render()
                + "\nPage "
                + page.page()
                + " | Total elements: "
                + page.totalElements();
    }

    public String renderSummary(SubmissionSummaryResponse sub) {
        return "Submission #"
                + sub.submissionId()
                + " | Problem #"
                + sub.problemId()
                + " ("
                + sub.problemTitle()
                + ")\nStatus: ["
                + sub.status()
                + "] | Tests: "
                + sub.passedTestCases()
                + "/"
                + sub.totalTestCases()
                + " | Max Time: "
                + sub.executionTimeMs()
                + " ms";
    }

    public String renderResult(SubmissionResultResponse result) {
        StringBuilder sb = new StringBuilder();
        sb.append("Submission #")
                .append(result.submissionId())
                .append("  [")
                .append(result.status())
                .append("]  (")
                .append(result.passedTestCases())
                .append("/")
                .append(result.totalTestCases())
                .append(" passed, ")
                .append(result.executionTimeMs())
                .append(" ms)\n");
        appendCompilerOutput(sb, result.compilerOutput());
        appendTestCaseTable(sb, result);
        return sb.toString();
    }

    public String renderQuality(SubmissionQualityReportResponse report) {
        if (!report.analyzed()) {
            return "\nCode Quality: [NOT ANALYZED]\n" + report.advisoryNote();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\nCode Quality Score: ")
                .append(report.qualityScore())
                .append("/100 (")
                .append(report.totalIssues())
                .append(" issues)\n");
        appendFindings(sb, report);
        sb.append("\nNote: ").append(report.advisoryNote());
        return sb.toString();
    }

    private void appendCompilerOutput(StringBuilder sb, String compilerOutput) {
        if (compilerOutput != null && !compilerOutput.isBlank()) {
            sb.append("\nCompiler Output:\n").append(compilerOutput.trim()).append('\n');
        }
    }

    private void appendTestCaseTable(StringBuilder sb, SubmissionResultResponse result) {
        if (result.testCaseResults().isEmpty()) {
            return;
        }
        AsciiTable table =
                AsciiTable.of("CASE", "VISIBILITY", "VERDICT", "MS", "INPUT", "EXPECTED", "ACTUAL");
        for (TestCaseResultResponse tc : result.testCaseResults()) {
            table.addRow(
                    tc.testCaseId(),
                    tc.visibility(),
                    "[" + tc.verdict() + "]",
                    tc.executionTimeMs(),
                    redactedOrValue(tc.input()),
                    redactedOrValue(tc.expectedOutput()),
                    redactedOrValue(tc.actualOutput()));
        }
        sb.append(table.render());
    }

    private void appendFindings(StringBuilder sb, SubmissionQualityReportResponse report) {
        if (report.findings().isEmpty()) {
            sb.append("No static quality issues reported.");
            return;
        }
        AsciiTable table = AsciiTable.of("LINE", "SEVERITY", "RULE", "MESSAGE", "SUGGESTION");
        for (QualityFindingResponse finding : report.findings()) {
            table.addRow(
                    finding.lineNumber(),
                    finding.severity(),
                    finding.ruleCode(),
                    finding.message(),
                    finding.suggestion());
        }
        sb.append(table.render());
    }

    private String redactedOrValue(String value) {
        return value == null ? "[REDACTED]" : value;
    }
}
